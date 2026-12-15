package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.campus.common.PageResult;
import com.example.campus.dto.AdminTradeQueryRequest;
import com.example.campus.dto.ProposalCreateRequest;
import com.example.campus.dto.TradeCreateRequest;
import com.example.campus.dto.TradeMessageRequest;
import com.example.campus.entity.CampusTradeLocation;
import com.example.campus.entity.Product;
import com.example.campus.entity.ProductImage;
import com.example.campus.entity.Trade;
import com.example.campus.entity.TradeAppointment;
import com.example.campus.entity.TradeHandover;
import com.example.campus.entity.TradeMessage;
import com.example.campus.entity.TradeProposal;
import com.example.campus.entity.TradeUrgency;
import com.example.campus.entity.User;
import com.example.campus.enums.AppointmentStatus;
import com.example.campus.enums.HandoverStatus;
import com.example.campus.enums.NotificationType;
import com.example.campus.enums.PayTiming;
import com.example.campus.enums.PaymentChannel;
import com.example.campus.enums.ProductStatus;
import com.example.campus.enums.ProposalStatus;
import com.example.campus.enums.TradeMessageType;
import com.example.campus.enums.TradeStatus;
import com.example.campus.exception.BusinessException;
import com.example.campus.mapper.ProductImageMapper;
import com.example.campus.mapper.ProductMapper;
import com.example.campus.mapper.TradeAppointmentMapper;
import com.example.campus.mapper.TradeHandoverMapper;
import com.example.campus.mapper.TradeMapper;
import com.example.campus.mapper.TradeMessageMapper;
import com.example.campus.mapper.TradeProposalMapper;
import com.example.campus.mapper.TradeUrgencyMapper;
import com.example.campus.mapper.UserMapper;
import com.example.campus.service.CampusTradeLocationService;
import com.example.campus.service.NotificationService;
import com.example.campus.service.PaymentAccountService;
import com.example.campus.service.ReturnRefundService;
import com.example.campus.service.SellerRatingService;
import com.example.campus.service.TradeFeeService;
import com.example.campus.service.TradePaymentService;
import com.example.campus.service.TradeService;
import com.example.campus.support.ProposalRules;
import com.example.campus.support.SmsSender;
import com.example.campus.support.TradeCompletionRules;
import com.example.campus.vo.AdminTradeVO;
import com.example.campus.vo.AppointmentVO;
import com.example.campus.vo.HandoverVO;
import com.example.campus.vo.ProposalVO;
import com.example.campus.vo.RatingVO;
import com.example.campus.vo.TradeDetailVO;
import com.example.campus.vo.TradeListVO;
import com.example.campus.vo.TradeMessageVO;
import com.example.campus.vo.TradeUrgencyVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TradeServiceImpl extends ServiceImpl<TradeMapper, Trade> implements TradeService {

    private static final String ROLE_BUYER = "BUYER";
    private static final String ROLE_SELLER = "SELLER";

    /**
     * 自动确认收货宽限期（天）。
     * 对齐闲鱼式担保：预约时间过后双方未确认、款项已到位且没有待处理退款时，
     * 系统自动确认收货并放款；款项未到位则按超时释放商品。面交场景默认 3 天。
     */
    @org.springframework.beans.factory.annotation.Value("${platform.trade.auto-confirm-days:3}")
    private long autoConfirmGraceDays;

    /**
     * 加急提醒的冷却时长。一次提醒就足以把对方从"没打开页面"变成"收到通知"，
     * 再点只是刷屏，所以同一交易同一方在冷却期内只允许成功加急一次。
     */
    private static final long URGENCY_COOLDOWN_MINUTES = 30;

    private static final DateTimeFormatter TRADE_NO_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final ProductMapper productMapper;
    private final ProductImageMapper productImageMapper;
    private final TradeProposalMapper proposalMapper;
    private final TradeMessageMapper messageMapper;
    private final TradeAppointmentMapper appointmentMapper;
    private final TradeHandoverMapper handoverMapper;
    private final TradeUrgencyMapper tradeUrgencyMapper;
    private final UserMapper userMapper;
    private final CampusTradeLocationService locationService;
    private final SellerRatingService sellerRatingService;
    private final NotificationService notificationService;
    private final TradePaymentService tradePaymentService;
    private final TradeFeeService tradeFeeService;
    private final PaymentAccountService paymentAccountService;
    private final ReturnRefundService returnRefundService;
    /** 短信通道：默认是只记录不真发的模拟实现，接真实网关时只换实现类 */
    private final SmsSender smsSender;

    // ==================== 发起交易 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createTrade(Long buyerId, TradeCreateRequest request) {
        Product product = productMapper.selectById(request.getProductId());
        if (product == null) {
            throw new BusinessException("商品不存在");
        }
        // 归属检查先于状态检查：卖家误点自己的商品时，
        // 若商品恰好已售出会先命中"商品已售出"，掩盖真正的原因
        if (product.getUserId().equals(buyerId)) {
            throw new BusinessException("不能对自己发布的商品发起交易");
        }
        requireTradable(product);
        requireActiveSeller(product.getUserId());
        requireNoOngoingTrade(product.getId(), buyerId);
        validateProposalRequest(request.getProposal());

        // 上面两次查询都是"先查后写"，并发下两个请求可能同时通过，
        // 因此真正的不变量交给数据库的 uk_active_trade（进行中交易唯一）兜底，
        // 冲突时翻译成与 requireNoOngoingTrade 一致的提示。
        Trade trade = new Trade();
        trade.setTradeNo(generateTradeNo());
        trade.setProductId(product.getId());
        trade.setBuyerId(buyerId);
        trade.setSellerId(product.getUserId());
        trade.setStatus(TradeStatus.PENDING_CONFIRM.name());
        trade.setBuyerConfirmed(0);
        trade.setSellerConfirmed(0);
        try {
            this.save(trade);
        } catch (DuplicateKeyException e) {
            if (String.valueOf(e.getMessage()).contains("uk_active_trade")) {
                throw new BusinessException("您已对该商品发起过交易，请勿重复发起");
            }
            // 交易号碰撞等其它唯一冲突仍交给全局异常处理统一兜底
            throw e;
        }

        // 发起交易时同时提交第一个方案（SRS 11.2）
        TradeProposal proposal = buildProposal(trade.getId(), buyerId, 1, request.getProposal());
        proposalMapper.insert(proposal);

        insertMessage(trade.getId(), buyerId, TradeMessageType.PROPOSAL,
                "买家提出交易方案：" + describe(proposal), proposal.getId());
        return trade.getId();
    }

    // ==================== 多轮协商 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createProposal(Long userId, Long tradeId, ProposalCreateRequest request) {
        Trade trade = getExistingTrade(tradeId);
        requireParticipant(trade, userId);
        refreshTimeBasedStatus(trade);
        validateProposalRequest(request);

        TradeStatus status = TradeStatus.of(trade.getStatus());
        if (status == null || !status.isNegotiable()) {
            throw new BusinessException("当前交易状态不能再提出新方案");
        }

        TradeProposal proposal = buildProposal(tradeId, userId, nextVersion(tradeId), request);
        proposalMapper.insert(proposal);

        // 其余待响应的方案被这一轮替代，但记录完整保留（SRS 12）
        supersedeOtherProposals(tradeId, proposal.getId());

        // 卖家首次响应后，交易从"待确认"进入"协商中"
        if (TradeStatus.PENDING_CONFIRM.name().equals(trade.getStatus())) {
            Trade update = new Trade();
            update.setId(tradeId);
            update.setStatus(TradeStatus.NEGOTIATING.name());
            this.updateById(update);
        }

        insertMessage(tradeId, userId, TradeMessageType.PROPOSAL,
                roleLabel(trade, userId) + "提出第" + proposal.getVersion() + "轮方案：" + describe(proposal),
                proposal.getId());
        return proposal.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void acceptProposal(Long userId, Long tradeId, Long proposalId) {
        Trade trade = getExistingTrade(tradeId);
        requireParticipant(trade, userId);
        refreshTimeBasedStatus(trade);

        TradeStatus status = TradeStatus.of(trade.getStatus());
        if (status == null || !status.isNegotiable()) {
            throw new BusinessException("当前交易状态不能接受方案");
        }

        TradeProposal proposal = getProposalInTrade(tradeId, proposalId);
        if (userId.equals(proposal.getProposerId())) {
            throw new BusinessException("不能接受自己提出的方案");
        }
        if (!ProposalStatus.PROPOSED.name().equals(proposal.getStatus())) {
            throw new BusinessException("该方案已失效，请查看最新方案");
        }

        // 并发关键点：用商品状态位做互斥闸。
        // 多个买家同时协商是允许的，但接受方案时只有第一个能把 ON_SALE 改成 RESERVED，
        // 其余请求 affectedRows=0 直接失败，从而保证一个商品同一时间只有一个有效预约。
        // 相比 SELECT FOR UPDATE 或分布式锁，条件更新无需自定义 SQL 且天然原子。
        int rows = productMapper.update(null, new LambdaUpdateWrapper<Product>()
                .eq(Product::getId, trade.getProductId())
                .eq(Product::getStatus, ProductStatus.ON_SALE.name())
                .set(Product::getStatus, ProductStatus.RESERVED.name()));
        if (rows == 0) {
            throw new BusinessException("该商品已被其他买家预约，无法达成交易");
        }

        proposalMapper.update(null, new LambdaUpdateWrapper<TradeProposal>()
                .eq(TradeProposal::getId, proposalId)
                .eq(TradeProposal::getStatus, ProposalStatus.PROPOSED.name())
                .set(TradeProposal::getStatus, ProposalStatus.ACCEPTED.name()));
        supersedeOtherProposals(tradeId, proposalId);

        TradeAppointment appointment = new TradeAppointment();
        appointment.setTradeId(tradeId);
        appointment.setCampusLocationId(proposal.getCampusLocationId());
        appointment.setLocationText(proposal.getLocationText());
        appointment.setTradeDate(proposal.getTradeDate());
        appointment.setStartTime(proposal.getTradeTimeStart());
        appointment.setEndTime(proposal.getTradeTimeEnd());
        appointment.setStatus(AppointmentStatus.CONFIRMED.name());
        // uk_trade_id 是第二道防线：万一有请求绕过上面的状态闸，也插不进第二个预约
        appointmentMapper.insert(appointment);

        Trade update = new Trade();
        update.setId(tradeId);
        update.setStatus(TradeStatus.RESERVED.name());
        update.setCurrentProposalId(proposalId);
        // 成交价取自被接受的方案并就此快照，此后不再跟随商品标价
        // 或任何前端提交值变化（SRS 18）
        update.setFinalPrice(proposal.getPrice());
        update.setExpireAt(computeExpireAt(proposal));
        update.setBuyerConfirmed(0);
        update.setSellerConfirmed(0);
        this.updateById(update);

        insertMessage(tradeId, null, TradeMessageType.SYSTEM,
                "双方已达成一致，成交价 " + proposal.getPrice() + " 元，预约 " + describe(proposal),
                proposalId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectProposal(Long userId, Long tradeId, Long proposalId) {
        Trade trade = getExistingTrade(tradeId);
        requireParticipant(trade, userId);
        refreshTimeBasedStatus(trade);

        TradeStatus status = TradeStatus.of(trade.getStatus());
        if (status == null || !status.isNegotiable()) {
            throw new BusinessException("当前交易状态不能拒绝方案");
        }

        TradeProposal proposal = getProposalInTrade(tradeId, proposalId);
        if (userId.equals(proposal.getProposerId())) {
            throw new BusinessException("不能拒绝自己提出的方案");
        }
        if (!ProposalStatus.PROPOSED.name().equals(proposal.getStatus())) {
            throw new BusinessException("该方案已失效");
        }

        proposalMapper.update(null, new LambdaUpdateWrapper<TradeProposal>()
                .eq(TradeProposal::getId, proposalId)
                .eq(TradeProposal::getStatus, ProposalStatus.PROPOSED.name())
                .set(TradeProposal::getStatus, ProposalStatus.REJECTED.name()));

        if (TradeStatus.PENDING_CONFIRM.name().equals(trade.getStatus())) {
            // 待确认阶段被拒绝，说明对方不接受这个交易意向，整笔交易关闭（计划书 11.3）
            Trade update = new Trade();
            update.setId(tradeId);
            update.setStatus(TradeStatus.REJECTED.name());
            this.updateById(update);

            proposalMapper.update(null, new LambdaUpdateWrapper<TradeProposal>()
                    .eq(TradeProposal::getTradeId, tradeId)
                    .eq(TradeProposal::getStatus, ProposalStatus.PROPOSED.name())
                    .set(TradeProposal::getStatus, ProposalStatus.CANCELLED.name()));

            insertMessage(tradeId, null, TradeMessageType.SYSTEM,
                    roleLabel(trade, userId) + "拒绝了交易意向，交易已关闭", proposalId);
        } else {
            // 协商中只否决这一轮，交易继续，双方可以提新方案
            insertMessage(tradeId, userId, TradeMessageType.SYSTEM,
                    roleLabel(trade, userId) + "拒绝了第" + proposal.getVersion() + "轮方案，可以继续协商",
                    proposalId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long sendMessage(Long userId, Long tradeId, TradeMessageRequest request) {
        Trade trade = getExistingTrade(tradeId);
        requireParticipant(trade, userId);
        refreshTimeBasedStatus(trade);

        TradeStatus status = TradeStatus.of(trade.getStatus());
        if (status != null && status.isFinal()) {
            throw new BusinessException("交易已结束，不能再发送消息");
        }

        TradeMessage message = new TradeMessage();
        message.setTradeId(tradeId);
        message.setSenderId(userId);
        message.setMessageType(TradeMessageType.TEXT.name());
        message.setContent(request.getContent());
        messageMapper.insert(message);
        return message.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelTrade(Long userId, Long tradeId) {
        Trade trade = getExistingTrade(tradeId);
        String role = requireParticipant(trade, userId);
        refreshTimeBasedStatus(trade);
        closeTrade(trade, (ROLE_BUYER.equals(role) ? "买家" : "卖家") + "取消了交易");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelByAdmin(Long tradeId, String reason) {
        Trade trade = getExistingTrade(tradeId);
        refreshTimeBasedStatus(trade);
        closeTrade(trade, StringUtils.hasText(reason)
                ? "管理员关闭了该交易：" + reason.trim()
                : "管理员关闭了该交易");
    }

    /**
     * 关闭交易并执行全部副作用，供"用户主动取消"与"管理员强制关闭"共用：
     * 条件更新状态位（并发下只有一个请求能推进）→ 已预约的商品释放回在售
     * → 作废预约与待决方案 → 写入系统留言留痕。
     */
    private void closeTrade(Trade trade, String systemMessage) {
        TradeStatus status = TradeStatus.of(trade.getStatus());
        if (status == null || !status.isCancellable()) {
            throw new BusinessException("当前交易状态不能取消");
        }

        // 条件更新：并发下两次取消只有一个能推进，另一个拿到友好提示而不是重复执行副作用
        int rows = this.baseMapper.update(null, new LambdaUpdateWrapper<Trade>()
                .eq(Trade::getId, trade.getId())
                .eq(Trade::getStatus, status.name())
                .set(Trade::getStatus, TradeStatus.CANCELLED.name()));
        if (rows == 0) {
            throw new BusinessException("交易状态已变更，请刷新后重试");
        }

        // 已生成预约的交易占用了商品，取消后必须把商品释放回在售
        if (TradeStatus.RESERVED.name().equals(trade.getStatus()) || TradeStatus.MEETING.name().equals(trade.getStatus())) {
            releaseProduct(trade.getProductId());
            appointmentMapper.update(null, new LambdaUpdateWrapper<TradeAppointment>()
                    .eq(TradeAppointment::getTradeId, trade.getId())
                    .in(TradeAppointment::getStatus,
                            AppointmentStatus.CONFIRMED.name(), AppointmentStatus.PENDING.name())
                    .set(TradeAppointment::getStatus, AppointmentStatus.CANCELLED.name()));
        }

        proposalMapper.update(null, new LambdaUpdateWrapper<TradeProposal>()
                .eq(TradeProposal::getTradeId, trade.getId())
                .eq(TradeProposal::getStatus, ProposalStatus.PROPOSED.name())
                .set(TradeProposal::getStatus, ProposalStatus.CANCELLED.name()));

        insertMessage(trade.getId(), null, TradeMessageType.SYSTEM, systemMessage, null);
    }

    // ==================== 加急提醒 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TradeUrgencyVO urgeTrade(Long userId, Long tradeId) {
        Trade trade = getExistingTrade(tradeId);
        String role = requireParticipant(trade, userId);
        refreshTimeBasedStatus(trade);

        TradeStatus status = TradeStatus.of(trade.getStatus());
        if (status == null || status.isFinal()) {
            throw new BusinessException("交易已结束，无需加急提醒");
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime lastUrgencyAt = latestUrgencyAt(tradeId, userId);
        if (lastUrgencyAt != null) {
            LocalDateTime nextAllowed = lastUrgencyAt.plusMinutes(URGENCY_COOLDOWN_MINUTES);
            if (nextAllowed.isAfter(now)) {
                // 向上取整，避免出现"请 0 分钟后再试"这种没意义的提示
                long minutes = Math.max(1, Duration.between(now, nextAllowed).toMinutes() + 1);
                throw new BusinessException("您刚刚已提醒过对方，请 " + minutes + " 分钟后再试");
            }
        }

        Long targetUserId = ROLE_BUYER.equals(role) ? trade.getSellerId() : trade.getBuyerId();
        User target = userMapper.selectById(targetUserId);
        String targetNickname = target != null && StringUtils.hasText(target.getNickname())
                ? target.getNickname() : "对方";
        String phone = target == null ? null : target.getPhone();

        String counterpartyLabel = ROLE_BUYER.equals(role) ? "卖家" : "买家";
        String selfLabel = roleLabel(trade, userId);

        // 短信是加分项而不是替代品：有手机号就短信 + 站内一起发；
        // 没有手机号也不会失败，站内通知始终兜底，保证对方一登录就能看到。
        // 短信走 SmsSender 通道，默认实现是"只记录不真发"的模拟实现，接真实网关时只换实现类。
        boolean hasPhone = StringUtils.hasText(phone);
        String maskedPhone = hasPhone ? maskPhone(phone) : null;
        boolean smsAccepted = hasPhone && smsSender.send(phone,
                selfLabel + "在交易 " + trade.getTradeNo() + " 中催您尽快响应");

        String content;
        if (smsAccepted) {
            content = "已同时通过短信（" + maskedPhone + "）和站内通知提醒" + counterpartyLabel
                    + " " + targetNickname + " 尽快处理本次交易";
        } else if (hasPhone) {
            content = "短信下发未成功，已通过站内通知提醒" + counterpartyLabel
                    + " " + targetNickname + " 尽快处理本次交易";
        } else {
            content = "对方未绑定手机号，已通过站内通知提醒 " + targetNickname + " 尽快处理本次交易";
        }

        TradeUrgency urgency = new TradeUrgency();
        urgency.setTradeId(tradeId);
        urgency.setUserId(userId);
        urgency.setUserRole(role);
        urgency.setTargetUserId(targetUserId);
        urgency.setSmsSent(smsAccepted ? 1 : 0);
        // 站内通知不依赖手机号，恒为已发
        urgency.setInAppSent(1);
        urgency.setContent(content);
        // 通道返回值决定状态：模拟实现恒为成功；接真实网关后下发失败会落到 FAILED
        urgency.setStatus(hasPhone && !smsAccepted ? "FAILED" : "SENT");
        tradeUrgencyMapper.insert(urgency);

        // 站内通知与短信并行发出，写失败也不影响已经发出的提醒
        notificationService.notify(targetUserId, NotificationType.TRADE_URGENCY.name(),
                "收到一条交易加急提醒",
                selfLabel + "在交易 " + trade.getTradeNo() + " 中催您尽快响应",
                "TRADE", tradeId);

        // 协商时间线里再留一条系统消息，双方回看记录时能看到这次提醒
        insertMessage(tradeId, null, TradeMessageType.SYSTEM,
                selfLabel + "发起了加急提醒（" + (smsAccepted ? "短信 + 站内通知" : "站内通知") + "对方）",
                null);

        TradeUrgencyVO vo = new TradeUrgencyVO();
        vo.setTradeId(tradeId);
        vo.setSmsSent(smsAccepted);
        vo.setInAppSent(true);
        vo.setTargetNickname(targetNickname);
        vo.setTargetPhoneMasked(maskedPhone);
        vo.setContent(content);
        vo.setUrgencyCount(Math.toIntExact(countUrgency(tradeId)));
        vo.setNextAllowedAt(now.plusMinutes(URGENCY_COOLDOWN_MINUTES));
        vo.setCooldownMinutes(Math.toIntExact(URGENCY_COOLDOWN_MINUTES));
        return vo;
    }

    /** 最近一次由该用户发起的加急时间，用于冷却判断 */
    private LocalDateTime latestUrgencyAt(Long tradeId, Long userId) {
        LambdaQueryWrapper<TradeUrgency> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeUrgency::getTradeId, tradeId)
                .eq(TradeUrgency::getUserId, userId)
                .orderByDesc(TradeUrgency::getCreatedAt)
                .orderByDesc(TradeUrgency::getId)
                .last("LIMIT 1");
        TradeUrgency latest = tradeUrgencyMapper.selectOne(wrapper);
        return latest == null ? null : latest.getCreatedAt();
    }

    private long countUrgency(Long tradeId) {
        LambdaQueryWrapper<TradeUrgency> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeUrgency::getTradeId, tradeId);
        return tradeUrgencyMapper.selectCount(wrapper);
    }

    /** 手机号脱敏：13800138000 → 138****8000；位数不足时整体隐去 */
    private String maskPhone(String phone) {
        if (!StringUtils.hasText(phone)) {
            return null;
        }
        String trimmed = phone.trim();
        if (trimmed.length() < 8) {
            return "****";
        }
        return trimmed.substring(0, 3) + "****" + trimmed.substring(trimmed.length() - 4);
    }

    // ==================== 当面双确认 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmByBuyer(Long userId, Long tradeId) {
        confirm(tradeId, userId, true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmBySeller(Long userId, Long tradeId) {
        confirm(tradeId, userId, false);
    }

    private void confirm(Long tradeId, Long userId, boolean byBuyer) {
        Trade trade = getExistingTrade(tradeId);
        String role = requireParticipant(trade, userId);
        refreshTimeBasedStatus(trade);

        if (byBuyer && !ROLE_BUYER.equals(role)) {
            throw new BusinessException("只有买家可以确认收货");
        }
        if (!byBuyer && !ROLE_SELLER.equals(role)) {
            throw new BusinessException("只有卖家可以确认交付");
        }
        if (!TradeStatus.MEETING.name().equals(trade.getStatus())) {
            throw new BusinessException("请到约定时间现场验货后再确认");
        }
        if (Integer.valueOf(1).equals(byBuyer ? trade.getBuyerConfirmed() : trade.getSellerConfirmed())) {
            throw new BusinessException(byBuyer ? "您已确认过收货" : "您已确认过交付");
        }
        // 交割验证是确认动作的前置条件，也是交易完成的硬门槛。
        // 在这一步拦下，是为了让"确认"不再是一句无法验证的声明：
        // 卖家谎称已交付时，他产生不出买家的核销记录；买家谎称未收到时，
        // 他也无法解释自己为什么核销过。
        if (!hasVerifiedHandover(tradeId)) {
            throw new BusinessException(byBuyer
                    ? "请先当面核销卖家出示的交割码，再确认收货"
                    : "请先生成交割码并让买家当面核销，再确认交付");
        }

        // 条件更新置位：eq(confirmed, 0) 让重复点击和并发双写只有一个能成功
        LambdaUpdateWrapper<Trade> setBit = new LambdaUpdateWrapper<Trade>()
                .eq(Trade::getId, tradeId)
                .eq(Trade::getStatus, TradeStatus.MEETING.name());
        if (byBuyer) {
            setBit.eq(Trade::getBuyerConfirmed, 0)
                    .set(Trade::getBuyerConfirmed, 1)
                    .set(Trade::getBuyerConfirmedAt, LocalDateTime.now());
        } else {
            setBit.eq(Trade::getSellerConfirmed, 0)
                    .set(Trade::getSellerConfirmed, 1)
                    .set(Trade::getSellerConfirmedAt, LocalDateTime.now());
        }
        if (this.baseMapper.update(null, setBit) == 0) {
            throw new BusinessException("请勿重复确认");
        }

        insertMessage(tradeId, null, TradeMessageType.SYSTEM,
                byBuyer ? "买家已确认收到商品" : "卖家已确认交付商品", null);

        tryComplete(tradeId);
    }

    /**
     * 双方都确认后才推进为 COMPLETED。
     * 单方确认只置自己的位，绝不直接写 COMPLETED（计划书 6.3）。
     *
     * 买家与卖家的确认请求即使同时到达，对 trade 和 product 的条件更新也只有一个
     * 能命中，另一个 affectedRows=0 后幂等返回，不会重复完成或重复置 SOLD。
     */
    private void tryComplete(Long tradeId) {
        Trade latest = this.getById(tradeId);
        // 钱货两清：除双方确认与款项外，还要求**交割已被买家当面核销**。
        // 判定交给纯函数，参数顺序即短路顺序——未双确认时不去查交割与支付汇总。
        if (latest == null || !TradeCompletionRules.canComplete(
                latest.getBuyerConfirmed(), latest.getSellerConfirmed(),
                hasVerifiedHandover(tradeId),
                () -> tradePaymentService.paymentSatisfied(latest))) {
            return;
        }

        int rows = this.baseMapper.update(null, new LambdaUpdateWrapper<Trade>()
                .eq(Trade::getId, tradeId)
                .eq(Trade::getStatus, TradeStatus.MEETING.name())
                .set(Trade::getStatus, TradeStatus.COMPLETED.name()));
        if (rows == 0) {
            return;
        }

        settleCompletion(latest, "交易已完成，担保款项已放款给卖家（模拟），买卖双方可以互相评价");
    }

    /**
     * 超时自动确认收货（闲鱼式）：到达确认截止时间后由系统代为确认并放款，
     * 避免交易无限挂着。
     *
     * 注意这里不一定是"双方都没点确认"：卖家完全可以先点了确认交付、
     * 只是买家一直没点，到点后同样走这条路径。
     */
    private void autoConfirmAndComplete(Trade trade) {
        LocalDateTime now = LocalDateTime.now();
        boolean buyerAlreadyConfirmed = Integer.valueOf(1).equals(trade.getBuyerConfirmed());
        boolean sellerAlreadyConfirmed = Integer.valueOf(1).equals(trade.getSellerConfirmed());

        LambdaUpdateWrapper<Trade> wrapper = new LambdaUpdateWrapper<Trade>()
                .eq(Trade::getId, trade.getId())
                .eq(Trade::getStatus, trade.getStatus())
                .set(Trade::getStatus, TradeStatus.COMPLETED.name());

        // 只补"没确认过"的那一方：
        // 已确认的一方必须保留其真实确认时间——审计时间线要能看出
        // "卖家在面交当天确认交付，几天后由系统代买家确认"，
        // 若在此处无条件覆盖，卖家的确认时间会退化成放款时间，争议取证时失真。
        // 判断依据取自本次读取到的 trade 快照：能走到这里说明它在读取时仍是
        // RESERVED/MEETING，而确认动作只发生在 MEETING 期间，因此快照里的确认标志可用。
        if (!buyerAlreadyConfirmed) {
            wrapper.set(Trade::getBuyerConfirmed, 1)
                    .set(Trade::getBuyerConfirmedAt, now);
        }
        if (!sellerAlreadyConfirmed) {
            wrapper.set(Trade::getSellerConfirmed, 1)
                    .set(Trade::getSellerConfirmedAt, now);
        }

        int rows = this.baseMapper.update(null, wrapper);
        if (rows == 0) {
            return;
        }
        trade.setStatus(TradeStatus.COMPLETED.name());
        // 内存对象同步标记，避免详情页出现"已完成但双方确认仍为否"的错觉
        if (!buyerAlreadyConfirmed) {
            trade.setBuyerConfirmed(1);
            trade.setBuyerConfirmedAt(now);
        }
        if (!sellerAlreadyConfirmed) {
            trade.setSellerConfirmed(1);
            trade.setSellerConfirmedAt(now);
        }
        settleCompletion(trade, describeAutoConfirm(buyerAlreadyConfirmed, sellerAlreadyConfirmed));
    }

    /** 自动确认的系统留言：说清是哪一方被系统代为确认，便于事后取证 */
    private String describeAutoConfirm(boolean buyerAlreadyConfirmed, boolean sellerAlreadyConfirmed) {
        if (buyerAlreadyConfirmed && sellerAlreadyConfirmed) {
            return "已超过确认时限，系统自动完成交易并放款给卖家（模拟）";
        }
        if (buyerAlreadyConfirmed) {
            return "已超过确认时限，卖家始终未确认交付，系统代为确认并放款给卖家（模拟）";
        }
        if (sellerAlreadyConfirmed) {
            return "已超过确认时限，买家始终未确认收货，系统代为确认收货并放款给卖家（模拟）";
        }
        return "已超过确认时限，系统自动确认收货并放款给卖家（模拟）";
    }

    /** 完成交易的收尾动作：放款、计费、商品转 SOLD、预约完成、写系统留言 */
    private void settleCompletion(Trade trade, String message) {
        // 放款：担保中的款项标记为已放款（模拟资金动作）
        tradePaymentService.releaseEscrow(trade.getId());
        // 成交才计费：取消与过期不计费
        tradeFeeService.generateForTrade(trade,
                tradePaymentService.confirmedAmount(trade.getId()),
                tradePaymentService.primaryPayChannel(trade));

        productMapper.update(null, new LambdaUpdateWrapper<Product>()
                .eq(Product::getId, trade.getProductId())
                .eq(Product::getStatus, ProductStatus.RESERVED.name())
                .set(Product::getStatus, ProductStatus.SOLD.name()));

        appointmentMapper.update(null, new LambdaUpdateWrapper<TradeAppointment>()
                .eq(TradeAppointment::getTradeId, trade.getId())
                .set(TradeAppointment::getStatus, AppointmentStatus.COMPLETED.name()));

        insertMessage(trade.getId(), null, TradeMessageType.SYSTEM, message, null);
    }

    // ==================== 查询 ====================

    @Override
    public PageResult<TradeListVO> pageMyTrades(Long userId, String role, String status,
                                               long current, long size) {
        LambdaQueryWrapper<Trade> wrapper = new LambdaQueryWrapper<>();
        // 用户ID由服务端强制，忽略任何来自请求的身份参数
        if (ROLE_BUYER.equalsIgnoreCase(role)) {
            wrapper.eq(Trade::getBuyerId, userId);
        } else if (ROLE_SELLER.equalsIgnoreCase(role)) {
            wrapper.eq(Trade::getSellerId, userId);
        } else {
            wrapper.and(w -> w.eq(Trade::getBuyerId, userId).or().eq(Trade::getSellerId, userId));
        }
        wrapper.eq(StringUtils.hasText(status), Trade::getStatus, status)
                .orderByDesc(Trade::getUpdatedAt)
                .orderByDesc(Trade::getId);

        Page<Trade> page = this.page(
                new Page<>(PageResult.normalizeCurrent(current), PageResult.normalizeSize(size)),
                wrapper);
        return PageResult.of(page, toListVOs(page.getRecords(), userId));
    }

    @Override
    public PageResult<AdminTradeVO> pageForAdmin(AdminTradeQueryRequest query) {
        LambdaQueryWrapper<Trade> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StringUtils.hasText(query.getStatus()), Trade::getStatus, query.getStatus())
                .eq(StringUtils.hasText(query.getRefundStatus()), Trade::getRefundStatus, query.getRefundStatus())
                // 关键词只匹配交易单号：管理员通常从举报单或用户反馈里拿到单号再回查
                .like(StringUtils.hasText(query.getKeyword()), Trade::getTradeNo, query.getKeyword())
                .orderByDesc(Trade::getCreatedAt)
                .orderByDesc(Trade::getId);

        Page<Trade> page = this.page(
                new Page<>(PageResult.normalizeCurrent(query.getCurrent()),
                        PageResult.normalizeSize(query.getSize())),
                wrapper);
        // 队列口径与详情页保持一致：打开交易管理时惰性推进超时争议，
        // 否则「待管理员处理」这个筛选要等有人先翻过详情才会更新
        page.getRecords().forEach(tradePaymentService::refreshTimeoutDisputes);
        return PageResult.of(page, toAdminVOs(page.getRecords()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TradeDetailVO getDetail(Long userId, Long tradeId) {
        Trade trade = getExistingTrade(tradeId);
        String role = requireParticipant(trade, userId);
        // 惰性推进时间相关状态，因此这个读接口也带事务
        refreshTimeBasedStatus(trade);

        // 收款确认可能是完成前的最后一步（先确认收货、后确认收款），
        // 因此读详情时再判一次，避免交易明明钱货两清却卡在 MEETING
        if (TradeStatus.MEETING.name().equals(trade.getStatus())) {
            tryComplete(tradeId);
            Trade refreshed = this.getById(tradeId);
            if (refreshed != null) {
                trade = refreshed;
            }
        }
        // 退货协商状态推进：约定到点 → 待双确认；超期未确认 → 转管理员（不自动退款）
        returnRefundService.refreshReturnStatus(trade);
        Trade afterReturn = this.getById(tradeId);
        if (afterReturn != null) {
            trade = afterReturn;
        }
        // 超时争议也在这条读路径上惰性推进：退款申请超期未处理、
        // 交易已过期但款项已到位 → 进管理端待处理队列
        tradePaymentService.refreshTimeoutDisputes(trade);
        Trade afterDispute = this.getById(tradeId);
        if (afterDispute != null) {
            trade = afterDispute;
        }

        TradeDetailVO vo = new TradeDetailVO();
        vo.setId(trade.getId());
        vo.setTradeNo(trade.getTradeNo());
        vo.setStatus(trade.getStatus());
        vo.setFinalPrice(trade.getFinalPrice());
        vo.setCurrentProposalId(trade.getCurrentProposalId());
        vo.setExpireAt(trade.getExpireAt());
        vo.setCreatedAt(trade.getCreatedAt());
        vo.setRole(role);
        vo.setBuyerConfirmed(trade.getBuyerConfirmed());
        vo.setBuyerConfirmedAt(trade.getBuyerConfirmedAt());
        vo.setSellerConfirmed(trade.getSellerConfirmed());
        vo.setSellerConfirmedAt(trade.getSellerConfirmedAt());
        vo.setBuyerId(trade.getBuyerId());

        Product product = productMapper.selectById(trade.getProductId());
        if (product != null) {
            vo.setProductId(product.getId());
            vo.setProductTitle(product.getTitle());
            vo.setProductPrice(product.getPrice());
            vo.setProductCondition(product.getCondition());
            vo.setProductImage(coverImageOf(product.getId()));
        }

        User buyer = userMapper.selectById(trade.getBuyerId());
        if (buyer != null) {
            vo.setBuyerNickname(buyer.getNickname());
            vo.setBuyerAvatar(buyer.getAvatar());
        }
        vo.setSeller(sellerRatingService.getSellerCredit(trade.getSellerId()));

        vo.setProposals(listProposals(trade));
        vo.setMessages(listMessages(trade));
        vo.setAppointment(buildAppointmentVO(findAppointment(tradeId)));

        RatingVO rating = sellerRatingService.getRatingByTrade(tradeId);
        vo.setRating(rating);

        TradeStatus status = TradeStatus.of(trade.getStatus());
        vo.setCanPropose(status != null && status.isNegotiable());
        vo.setCanCancel(status != null && status.isCancellable());

        boolean myConfirmPending = ROLE_BUYER.equals(role)
                ? !Integer.valueOf(1).equals(trade.getBuyerConfirmed())
                : !Integer.valueOf(1).equals(trade.getSellerConfirmed());
        vo.setCanConfirm(TradeStatus.MEETING.name().equals(trade.getStatus()) && myConfirmPending);

        // 交割验证：既是完成判定的一部分，也决定"确认"按钮此刻能不能点。
        // 前端据此在核销前就把按钮置灰并说明原因，而不是等用户点下去才报错。
        boolean handoverVerified = hasVerifiedHandover(tradeId);
        HandoverVO handoverVO = buildHandoverVO(trade, userId, handoverVerified);
        vo.setHandover(handoverVO);
        vo.setCanConfirmNow(Boolean.TRUE.equals(vo.getCanConfirm()) && handoverVerified);
        if (Boolean.TRUE.equals(vo.getCanConfirm()) && !handoverVerified) {
            vo.setConfirmBlockedReason(ROLE_BUYER.equals(role)
                    ? "请先当面核销卖家出示的交割码，再确认收货"
                    : "请先生成交割码并让买家当面核销，再确认交付");
        }

        // 互评：买卖双方各自在完成且本人未评价时有评价资格（SRS 10.1 扩展）
        vo.setCanRate(TradeStatus.COMPLETED.name().equals(trade.getStatus())
                && !sellerRatingService.hasRated(tradeId, role));

        vo.setHasPendingProposalFromOther(vo.getProposals().stream()
                .anyMatch(p -> ProposalStatus.PROPOSED.name().equals(p.getStatus())
                        && !userId.equals(p.getProposerId())));

        // 加急：交易未结束就能用；冷却期内 canUrge 仍为 true，
        // 前端据 nextUrgeAllowedAt 把按钮置灰并提示，后端在 urgeTrade 里再拦一次
        vo.setCanUrge(status != null && !status.isFinal());
        LocalDateTime lastUrgencyAt = latestUrgencyAt(tradeId, userId);
        LocalDateTime nextUrgeAt = lastUrgencyAt == null
                ? null : lastUrgencyAt.plusMinutes(URGENCY_COOLDOWN_MINUTES);
        vo.setNextUrgeAllowedAt(nextUrgeAt != null && nextUrgeAt.isAfter(LocalDateTime.now())
                ? nextUrgeAt : null);
        vo.setUrgeCooldownMinutes(Math.toIntExact(URGENCY_COOLDOWN_MINUTES));

        // 支付与担保（模拟担保：平台不代收资金，只记录与确认）
        vo.setPaymentSummary(tradePaymentService.summarize(trade, userId));
        boolean payWindow = TradeStatus.RESERVED.name().equals(trade.getStatus())
                || TradeStatus.MEETING.name().equals(trade.getStatus());
        vo.setCanDeclarePayment(payWindow);
        boolean revealable = payWindow || TradeStatus.COMPLETED.name().equals(trade.getStatus());
        // 收款方式只对这笔交易的买家开放，其他角色拿到的永远是空列表
        vo.setSellerPaymentAccounts(revealable && trade.getBuyerId().equals(userId)
                ? paymentAccountService.listForBuyer(userId, tradeId)
                : List.of());
        vo.setReturnNegotiation(returnRefundService.summarize(trade, userId));

        return vo;
    }

    // ==================== 状态机与时间推进 ====================

    /**
     * 惰性推进与时间相关的状态，不依赖定时任务。
     *
     * 课程项目不会长期运行服务，@Scheduled 在多实例下还会重复执行，
     * 因此改为在每次读取交易时按需推进，行为可预测且答辩演示时一致：
     *   RESERVED / MEETING 且超过宽限期 → EXPIRED，商品释放回在售
     *   RESERVED 且已到预约日期        → MEETING，等待现场双确认
     */
    private void refreshTimeBasedStatus(Trade trade) {
        String current = trade.getStatus();
        if (!TradeStatus.RESERVED.name().equals(current) && !TradeStatus.MEETING.name().equals(current)) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();

        if (trade.getExpireAt() != null && trade.getExpireAt().isBefore(now)) {
            // 闲鱼式超时规则：款项已到位且没有待处理退款 → 自动确认收货并放款；
            // 否则按"超时未完成"释放商品，两条件都不满足时不能默默吞掉这笔交易
            // 闲鱼式超时规则：款项已到位、没有待处理退款，**且交割已被买家当面核销**时，
            // 才自动确认收货并放款。最后一条是本次新增的硬门槛：
            // 没有核销记录说明买家从未到场，「买家忘记取货」与「卖家谎称已交付」
            // 在系统里无法区分，此时放款等于替卖家的单方声明背书，
            // 因此一律按"超时未完成"处理，钱留在担保、商品释放。
            if (tradePaymentService.paymentSatisfied(trade)
                    && !tradePaymentService.hasPendingRefund(trade.getId())
                    && hasVerifiedHandover(trade.getId())) {
                autoConfirmAndComplete(trade);
                return;
            }
            int rows = this.baseMapper.update(null, new LambdaUpdateWrapper<Trade>()
                    .eq(Trade::getId, trade.getId())
                    .eq(Trade::getStatus, current)
                    .set(Trade::getStatus, TradeStatus.EXPIRED.name()));
            if (rows == 0) {
                return;
            }
            releaseProduct(trade.getProductId());
            appointmentMapper.update(null, new LambdaUpdateWrapper<TradeAppointment>()
                    .eq(TradeAppointment::getTradeId, trade.getId())
                    .in(TradeAppointment::getStatus,
                            AppointmentStatus.CONFIRMED.name(), AppointmentStatus.PENDING.name())
                    .set(TradeAppointment::getStatus, AppointmentStatus.EXPIRED.name()));
            insertMessage(trade.getId(), null, TradeMessageType.SYSTEM,
                    "预约已超期未完成确认，交易自动关闭", null);
            trade.setStatus(TradeStatus.EXPIRED.name());
            return;
        }

        if (TradeStatus.RESERVED.name().equals(current) && isAppointmentDateReached(trade.getId(), now)) {
            int rows = this.baseMapper.update(null, new LambdaUpdateWrapper<Trade>()
                    .eq(Trade::getId, trade.getId())
                    .eq(Trade::getStatus, TradeStatus.RESERVED.name())
                    .set(Trade::getStatus, TradeStatus.MEETING.name()));
            if (rows > 0) {
                trade.setStatus(TradeStatus.MEETING.name());
                insertMessage(trade.getId(), null, TradeMessageType.SYSTEM,
                        "已到预约时间，请现场验货后由双方确认", null);
            }
        }
    }

    private boolean isAppointmentDateReached(Long tradeId, LocalDateTime now) {
        TradeAppointment appointment = findAppointment(tradeId);
        return appointment != null && !appointment.getTradeDate().isAfter(now.toLocalDate());
    }

    /** 把商品从 RESERVED 释放回 ON_SALE，条件更新避免误改已售出的商品 */
    private void releaseProduct(Long productId) {
        productMapper.update(null, new LambdaUpdateWrapper<Product>()
                .eq(Product::getId, productId)
                .eq(Product::getStatus, ProductStatus.RESERVED.name())
                .set(Product::getStatus, ProductStatus.ON_SALE.name()));
    }

    // ==================== 交割验证 ====================

    /**
     * 交割是否已被买家当面核销。
     *
     * 这是交易完成的硬门槛，也是"卖家谎称已交付"这一漏洞的封堵点：
     * 卖家无法把一个只有买家当面才能拿到的码给出去，因此产生不了核销记录。
     * 直接查库而不复用 HandoverService，是为了避免与 TradeServiceImpl 形成循环依赖。
     */
    private boolean hasVerifiedHandover(Long tradeId) {
        LambdaQueryWrapper<TradeHandover> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeHandover::getTradeId, tradeId)
                .eq(TradeHandover::getStatus, HandoverStatus.REDEEMED.name());
        return handoverMapper.selectCount(wrapper) > 0;
    }

    /**
     * 组装交易详情里的交割信息。
     * 交割码明文从不回显——库里只有哈希，出码响应是唯一一次返回明文的时机。
     */
    private HandoverVO buildHandoverVO(Trade trade, Long userId, boolean verified) {
        LambdaQueryWrapper<TradeHandover> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeHandover::getTradeId, trade.getId());
        TradeHandover handover = handoverMapper.selectOne(wrapper);
        if (handover == null) {
            return null;
        }

        boolean redeemed = HandoverStatus.REDEEMED.name().equals(handover.getStatus());
        boolean isBuyer = trade.getBuyerId().equals(userId);
        boolean isSeller = trade.getSellerId().equals(userId);
        // 只有"已达成预约且尚未完成"的交易才需要交割验证
        boolean statusIssuable = TradeStatus.RESERVED.name().equals(trade.getStatus())
                || TradeStatus.MEETING.name().equals(trade.getStatus());

        HandoverVO vo = new HandoverVO();
        vo.setId(handover.getId());
        vo.setTradeId(handover.getTradeId());
        vo.setStatus(handover.getStatus());
        vo.setCodeVersion(handover.getCodeVersion());
        vo.setGeneratedAt(handover.getGeneratedAt());
        vo.setRedeemedAt(handover.getRedeemedAt());
        vo.setBuyerRemark(handover.getBuyerRemark());
        vo.setLocationCaptured(handover.getRedeemLat() != null && handover.getRedeemLng() != null);
        vo.setVerified(redeemed && verified);
        vo.setCanIssueCode(isSeller && statusIssuable && !redeemed);
        vo.setCanRedeem(isBuyer && statusIssuable && !redeemed);

        if (handover.getRedeemedBy() != null) {
            User redeemer = userMapper.selectById(handover.getRedeemedBy());
            vo.setRedeemedByNickname(redeemer == null ? null : redeemer.getNickname());
        }
        vo.setPhotoUrls(readHandoverPhotos(handover.getPhotoUrls()));
        return vo;
    }

    /** 交接照片以 JSON 数组落库，解析失败时按"无照片"处理，不影响详情可读性 */
    private List<String> readHandoverPhotos(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper()
                    .readValue(json, new com.fasterxml.jackson.core.type.TypeReference<List<String>>() {
                    });
        } catch (Exception e) {
            return List.of();
        }
    }

    // ==================== 内部工具 ====================

    private List<TradeListVO> toListVOs(List<Trade> trades, Long currentUserId) {
        if (trades == null || trades.isEmpty()) {
            return List.of();
        }

        Set<Long> tradeIds = trades.stream().map(Trade::getId).collect(Collectors.toSet());
        Set<Long> productIds = trades.stream().map(Trade::getProductId).collect(Collectors.toSet());
        Set<Long> userIds = new HashSet<>();
        trades.forEach(t -> {
            userIds.add(t.getBuyerId());
            userIds.add(t.getSellerId());
        });

        Map<Long, Product> products = productMapper.selectBatchIds(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        Map<Long, User> users = userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        Map<Long, String> coverImages = loadCoverImages(productIds);

        LambdaQueryWrapper<TradeAppointment> appointmentWrapper = new LambdaQueryWrapper<>();
        appointmentWrapper.in(TradeAppointment::getTradeId, tradeIds);
        Map<Long, TradeAppointment> appointments = appointmentMapper.selectList(appointmentWrapper).stream()
                .collect(Collectors.toMap(TradeAppointment::getTradeId, Function.identity()));

        // 尚未达成一致时列表也要显示价格，取每笔交易最新一轮方案的报价
        Map<Long, BigDecimal> latestPrices = loadLatestProposalPrices(tradeIds);

        return trades.stream().map(trade -> {
            TradeListVO vo = new TradeListVO();
            vo.setId(trade.getId());
            vo.setTradeNo(trade.getTradeNo());
            vo.setProductId(trade.getProductId());
            vo.setStatus(trade.getStatus());
            vo.setCreatedAt(trade.getCreatedAt());
            vo.setPrice(trade.getFinalPrice() != null
                    ? trade.getFinalPrice()
                    : latestPrices.get(trade.getId()));

            Product product = products.get(trade.getProductId());
            if (product != null) {
                vo.setProductTitle(product.getTitle());
                vo.setProductImage(coverImages.get(product.getId()));
            }

            boolean isBuyer = trade.getBuyerId().equals(currentUserId);
            vo.setRole(isBuyer ? ROLE_BUYER : ROLE_SELLER);
            Long counterpartyId = isBuyer ? trade.getSellerId() : trade.getBuyerId();
            User counterparty = users.get(counterpartyId);
            vo.setCounterpartyNickname(counterparty != null ? counterparty.getNickname() : null);

            TradeAppointment appointment = appointments.get(trade.getId());
            if (appointment != null) {
                vo.setAppointmentDate(appointment.getTradeDate());
                vo.setAppointmentLocation(resolveLocationName(
                        appointment.getCampusLocationId(), appointment.getLocationText()));
            }
            return vo;
        }).toList();
    }

    /**
     * 管理端列表转换：需要同时带出买卖双方昵称，因此不能复用只带"对方"的 toListVOs。
     * 关联数据一次性批量加载，避免每行一次 N+1 查询。
     */
    private List<AdminTradeVO> toAdminVOs(List<Trade> trades) {
        if (trades == null || trades.isEmpty()) {
            return List.of();
        }

        Set<Long> tradeIds = trades.stream().map(Trade::getId).collect(Collectors.toSet());
        Set<Long> productIds = trades.stream().map(Trade::getProductId).collect(Collectors.toSet());
        Set<Long> userIds = new HashSet<>();
        trades.forEach(t -> {
            userIds.add(t.getBuyerId());
            userIds.add(t.getSellerId());
        });

        Map<Long, Product> products = productMapper.selectBatchIds(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        Map<Long, User> users = userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        Map<Long, BigDecimal> latestPrices = loadLatestProposalPrices(tradeIds);

        LambdaQueryWrapper<TradeAppointment> appointmentWrapper = new LambdaQueryWrapper<>();
        appointmentWrapper.in(TradeAppointment::getTradeId, tradeIds);
        Map<Long, TradeAppointment> appointments = appointmentMapper.selectList(appointmentWrapper).stream()
                .collect(Collectors.toMap(TradeAppointment::getTradeId, Function.identity()));

        return trades.stream().map(trade -> {
            AdminTradeVO vo = new AdminTradeVO();
            vo.setId(trade.getId());
            vo.setTradeNo(trade.getTradeNo());
            vo.setStatus(trade.getStatus());
            vo.setRefundStatus(trade.getRefundStatus());
            vo.setProductId(trade.getProductId());
            vo.setCreatedAt(trade.getCreatedAt());
            // 与前台列表口径一致：已成交用成交价快照，协商中用最新一轮报价
            vo.setPrice(trade.getFinalPrice() != null
                    ? trade.getFinalPrice()
                    : latestPrices.get(trade.getId()));

            Product product = products.get(trade.getProductId());
            if (product != null) {
                vo.setProductTitle(product.getTitle());
            }
            User buyer = users.get(trade.getBuyerId());
            vo.setBuyerNickname(buyer != null ? buyer.getNickname() : null);
            User seller = users.get(trade.getSellerId());
            vo.setSellerNickname(seller != null ? seller.getNickname() : null);

            TradeAppointment appointment = appointments.get(trade.getId());
            if (appointment != null) {
                vo.setAppointmentDate(appointment.getTradeDate());
                vo.setAppointmentLocation(resolveLocationName(
                        appointment.getCampusLocationId(), appointment.getLocationText()));
            }
            return vo;
        }).toList();
    }

    private Map<Long, String> loadCoverImages(Set<Long> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        LambdaQueryWrapper<ProductImage> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(ProductImage::getProductId, productIds)
                .orderByAsc(ProductImage::getSort)
                .orderByAsc(ProductImage::getId);
        // 合并函数保留先出现的那张，即 sort 最小的封面图
        return productImageMapper.selectList(wrapper).stream()
                .collect(Collectors.toMap(ProductImage::getProductId, ProductImage::getImageUrl,
                        (first, second) -> first));
    }

    private Map<Long, BigDecimal> loadLatestProposalPrices(Set<Long> tradeIds) {
        if (tradeIds.isEmpty()) {
            return Map.of();
        }
        LambdaQueryWrapper<TradeProposal> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(TradeProposal::getTradeId, tradeIds)
                .orderByAsc(TradeProposal::getTradeId)
                .orderByAsc(TradeProposal::getVersion);
        // 按 version 升序遍历，后写入的即最新一轮，直接覆盖
        Map<Long, BigDecimal> prices = new HashMap<>();
        for (TradeProposal proposal : proposalMapper.selectList(wrapper)) {
            prices.put(proposal.getTradeId(), proposal.getPrice());
        }
        return prices;
    }

    private List<ProposalVO> listProposals(Trade trade) {
        LambdaQueryWrapper<TradeProposal> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeProposal::getTradeId, trade.getId())
                .orderByAsc(TradeProposal::getVersion);
        List<TradeProposal> proposals = proposalMapper.selectList(wrapper);
        if (proposals.isEmpty()) {
            return List.of();
        }

        Set<Long> proposerIds = proposals.stream()
                .map(TradeProposal::getProposerId).collect(Collectors.toSet());
        Map<Long, User> proposers = userMapper.selectBatchIds(proposerIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        return proposals.stream().map(proposal -> {
            ProposalVO vo = new ProposalVO();
            vo.setId(proposal.getId());
            vo.setTradeId(proposal.getTradeId());
            vo.setProposerId(proposal.getProposerId());
            vo.setPrice(proposal.getPrice());
            vo.setCampusLocationId(proposal.getCampusLocationId());
            vo.setLocationName(resolveLocationName(proposal.getCampusLocationId(), null));
            vo.setLocationText(proposal.getLocationText());
            vo.setTradeDate(proposal.getTradeDate());
            vo.setTradeTimeStart(proposal.getTradeTimeStart());
            vo.setTradeTimeEnd(proposal.getTradeTimeEnd());
            vo.setMessage(proposal.getMessage());
            vo.setPayChannel(proposal.getPayChannel());
            PaymentChannel payChannel = PaymentChannel.of(proposal.getPayChannel());
            vo.setPayChannelLabel(proposal.getPayChannel() == null ? null
                    : (payChannel == null ? proposal.getPayChannel() : payChannel.getLabel()));
            vo.setPayTiming(proposal.getPayTiming());
            PayTiming payTiming = PayTiming.of(proposal.getPayTiming());
            vo.setPayTimingLabel(proposal.getPayTiming() == null ? null
                    : (payTiming == null ? proposal.getPayTiming() : payTiming.getLabel()));
            vo.setDepositAmount(proposal.getDepositAmount());
            vo.setStatus(proposal.getStatus());
            vo.setVersion(proposal.getVersion());
            vo.setCreatedAt(proposal.getCreatedAt());
            vo.setProposerIsBuyer(trade.getBuyerId().equals(proposal.getProposerId()));
            User proposer = proposers.get(proposal.getProposerId());
            vo.setProposerNickname(proposer != null ? proposer.getNickname() : null);
            return vo;
        }).toList();
    }

    private List<TradeMessageVO> listMessages(Trade trade) {
        LambdaQueryWrapper<TradeMessage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeMessage::getTradeId, trade.getId())
                .orderByAsc(TradeMessage::getCreatedAt)
                .orderByAsc(TradeMessage::getId);
        List<TradeMessage> messages = messageMapper.selectList(wrapper);
        if (messages.isEmpty()) {
            return List.of();
        }

        Set<Long> senderIds = messages.stream()
                .map(TradeMessage::getSenderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, User> senders = senderIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(senderIds).stream()
                        .collect(Collectors.toMap(User::getId, Function.identity()));

        return messages.stream().map(message -> {
            TradeMessageVO vo = new TradeMessageVO();
            vo.setId(message.getId());
            vo.setSenderId(message.getSenderId());
            vo.setMessageType(message.getMessageType());
            vo.setContent(message.getContent());
            vo.setRelatedProposalId(message.getRelatedProposalId());
            vo.setCreatedAt(message.getCreatedAt());
            User sender = message.getSenderId() == null ? null : senders.get(message.getSenderId());
            vo.setSenderNickname(sender != null ? sender.getNickname() : "系统");
            return vo;
        }).toList();
    }

    private AppointmentVO buildAppointmentVO(TradeAppointment appointment) {
        if (appointment == null) {
            return null;
        }
        AppointmentVO vo = new AppointmentVO();
        vo.setId(appointment.getId());
        vo.setTradeId(appointment.getTradeId());
        vo.setLocationText(appointment.getLocationText());
        vo.setTradeDate(appointment.getTradeDate());
        vo.setStartTime(appointment.getStartTime());
        vo.setEndTime(appointment.getEndTime());
        vo.setStatus(appointment.getStatus());
        if (appointment.getCampusLocationId() != null) {
            CampusTradeLocation location = locationService.getById(appointment.getCampusLocationId());
            if (location != null) {
                vo.setCampus(location.getCampus());
                vo.setArea(location.getArea());
                vo.setLocationName(location.getName());
            }
        }
        return vo;
    }

    private TradeAppointment findAppointment(Long tradeId) {
        LambdaQueryWrapper<TradeAppointment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeAppointment::getTradeId, tradeId).last("LIMIT 1");
        return appointmentMapper.selectOne(wrapper);
    }

    private String coverImageOf(Long productId) {
        LambdaQueryWrapper<ProductImage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProductImage::getProductId, productId)
                .orderByAsc(ProductImage::getSort)
                .orderByAsc(ProductImage::getId)
                .last("LIMIT 1");
        ProductImage image = productImageMapper.selectOne(wrapper);
        return image == null ? null : image.getImageUrl();
    }

    private Trade getExistingTrade(Long tradeId) {
        Trade trade = tradeId == null ? null : this.getById(tradeId);
        if (trade == null) {
            throw new BusinessException("交易不存在");
        }
        return trade;
    }

    /**
     * 归属权检查：只有交易双方能看到协商内容（SRS 31 第7条）。
     * 前端隐藏入口不能代替这层后端校验（计划书 17.4）。
     */
    private String requireParticipant(Trade trade, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "未登录或登录已过期");
        }
        if (trade.getBuyerId().equals(userId)) {
            return ROLE_BUYER;
        }
        if (trade.getSellerId().equals(userId)) {
            return ROLE_SELLER;
        }
        throw new BusinessException(403, "无权查看该交易");
    }

    private TradeProposal getProposalInTrade(Long tradeId, Long proposalId) {
        TradeProposal proposal = proposalId == null ? null : proposalMapper.selectById(proposalId);
        if (proposal == null || !proposal.getTradeId().equals(tradeId)) {
            throw new BusinessException("交易方案不存在");
        }
        return proposal;
    }

    private void requireTradable(Product product) {
        String status = product.getStatus();
        if (ProductStatus.SOLD.name().equals(status)) {
            throw new BusinessException("商品已售出，无法发起交易");
        }
        if (ProductStatus.RESERVED.name().equals(status)) {
            throw new BusinessException("商品已被预约，暂时无法发起交易");
        }
        if (!ProductStatus.ON_SALE.name().equals(status)) {
            throw new BusinessException("该商品当前不可交易");
        }
    }

    private void requireActiveSeller(Long sellerId) {
        User seller = userMapper.selectById(sellerId);
        if (seller == null || !Integer.valueOf(1).equals(seller.getStatus())) {
            throw new BusinessException("该卖家账号已被禁用，无法发起交易");
        }
    }

    /** 同一买家对同一商品不应有多个进行中的交易 */
    private void requireNoOngoingTrade(Long productId, Long buyerId) {
        LambdaQueryWrapper<Trade> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Trade::getProductId, productId)
                .eq(Trade::getBuyerId, buyerId)
                .notIn(Trade::getStatus, finalStatusNames());
        if (this.count(wrapper) > 0) {
            throw new BusinessException("您已对该商品发起过交易，请勿重复发起");
        }
    }

    private List<String> finalStatusNames() {
        return Arrays.stream(TradeStatus.values())
                .filter(TradeStatus::isFinal)
                .map(TradeStatus::name)
                .toList();
    }

    private void validateProposalRequest(ProposalCreateRequest request) {
        // 与数据库无关的规则在 ProposalRules 里，便于单元测试直接覆盖
        ProposalRules.validate(request);
        // 允许自定义地点，但选了预设点就必须真实存在且启用（SRS 15）——这条要查库，留在服务层
        if (request.getCampusLocationId() != null) {
            locationService.getExisting(request.getCampusLocationId());
        }
    }

    private TradeProposal buildProposal(Long tradeId, Long proposerId, int version,
                                        ProposalCreateRequest request) {
        TradeProposal proposal = new TradeProposal();
        proposal.setTradeId(tradeId);
        proposal.setProposerId(proposerId);
        proposal.setVersion(version);
        proposal.setPrice(request.getPrice());
        proposal.setCampusLocationId(request.getCampusLocationId());
        proposal.setLocationText(request.getLocationText());
        proposal.setTradeDate(request.getTradeDate());
        proposal.setTradeTimeStart(request.getTradeTimeStart());
        proposal.setTradeTimeEnd(request.getTradeTimeEnd());
        proposal.setMessage(request.getMessage());
        proposal.setPayChannel(request.getPayChannel());
        proposal.setPayTiming(request.getPayTiming());
        proposal.setDepositAmount(request.getDepositAmount());
        proposal.setStatus(ProposalStatus.PROPOSED.name());
        return proposal;
    }

    private void supersedeOtherProposals(Long tradeId, Long keepProposalId) {
        proposalMapper.update(null, new LambdaUpdateWrapper<TradeProposal>()
                .eq(TradeProposal::getTradeId, tradeId)
                .eq(TradeProposal::getStatus, ProposalStatus.PROPOSED.name())
                .ne(TradeProposal::getId, keepProposalId)
                .set(TradeProposal::getStatus, ProposalStatus.SUPERSEDED.name()));
    }

    private int nextVersion(Long tradeId) {
        LambdaQueryWrapper<TradeProposal> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeProposal::getTradeId, tradeId)
                .orderByDesc(TradeProposal::getVersion)
                .last("LIMIT 1");
        TradeProposal latest = proposalMapper.selectOne(wrapper);
        // 并发提交可能算出同一个 version，此时 uk_trade_version 会拦下后到的那条
        return latest == null ? 1 : latest.getVersion() + 1;
    }

    private void insertMessage(Long tradeId, Long senderId, TradeMessageType type,
                               String content, Long relatedProposalId) {
        TradeMessage message = new TradeMessage();
        message.setTradeId(tradeId);
        message.setSenderId(senderId);
        message.setMessageType(type.name());
        message.setContent(content);
        message.setRelatedProposalId(relatedProposalId);
        messageMapper.insert(message);
    }

    /** 预约结束后再留出一段宽限期供双方现场确认 */
    private LocalDateTime computeExpireAt(TradeProposal proposal) {
        LocalTime end = proposal.getTradeTimeEnd() != null
                ? proposal.getTradeTimeEnd()
                : LocalTime.of(23, 59);
        return LocalDateTime.of(proposal.getTradeDate(), end).plusDays(autoConfirmGraceDays);
    }

    private String generateTradeNo() {
        // 秒级时间戳 + 6 位随机数，长度 21，落在 VARCHAR(32) 内。
        // 极端碰撞由 uk_trade_no 兜底，转成友好提示而不是产生重复单号。
        return "T" + LocalDateTime.now().format(TRADE_NO_TIME)
                + ThreadLocalRandom.current().nextInt(100000, 1000000);
    }

    private String roleLabel(Trade trade, Long userId) {
        return trade.getBuyerId().equals(userId) ? "买家" : "卖家";
    }

    private String resolveLocationName(Long locationId, String fallbackText) {
        if (locationId != null) {
            CampusTradeLocation location = locationService.getById(locationId);
            if (location != null) {
                return location.getName();
            }
        }
        return fallbackText;
    }

    private String describe(TradeProposal proposal) {
        List<String> parts = new ArrayList<>();
        parts.add(proposal.getPrice() + "元");
        parts.add(proposal.getTradeDate() + " " + proposal.getTradeTimeStart());
        String place = resolveLocationName(proposal.getCampusLocationId(), proposal.getLocationText());
        if (StringUtils.hasText(place)) {
            parts.add(place);
        }
        return String.join(" / ", parts);
    }
}
