package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.campus.dto.ProposalCreateRequest;
import com.example.campus.entity.CampusTradeLocation;
import com.example.campus.entity.Trade;
import com.example.campus.entity.TradeMessage;
import com.example.campus.entity.TradePayment;
import com.example.campus.entity.TradeProposal;
import com.example.campus.entity.User;
import com.example.campus.enums.PaymentStatus;
import com.example.campus.enums.RefundStatus;
import com.example.campus.enums.TradeMessageType;
import com.example.campus.enums.TradeStatus;
import com.example.campus.exception.BusinessException;
import com.example.campus.mapper.TradeMapper;
import com.example.campus.mapper.TradeMessageMapper;
import com.example.campus.mapper.TradePaymentMapper;
import com.example.campus.mapper.TradeProposalMapper;
import com.example.campus.mapper.UserMapper;
import com.example.campus.service.CampusTradeLocationService;
import com.example.campus.service.ReturnRefundService;
import com.example.campus.service.TradePaymentService;
import com.example.campus.vo.ReturnNegotiationVO;
import com.example.campus.vo.ReturnProposalVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 退货协商实现（校内面交，不走物流寄回）。
 *
 * 与购买协商共用 trade_proposal 表，用 phase=RETURN 区分；
 * 达成一致后到点当面退还，双方双确认后退款登记生效。
 * 超过期限未确认 → NEEDS_MANUAL 转管理员，按约定不自动放款、不自动扣款。
 */
@Service
@RequiredArgsConstructor
public class ReturnRefundServiceImpl implements ReturnRefundService {

    private static final String PHASE_RETURN = "RETURN";
    private static final String STATUS_PROPOSED = "PROPOSED";
    private static final String STATUS_ACCEPTED = "ACCEPTED";
    private static final String STATUS_REJECTED = "REJECTED";
    private static final String STATUS_SUPERSEDED = "SUPERSEDED";

    private final TradeMapper tradeMapper;
    private final TradeProposalMapper proposalMapper;
    private final TradeMessageMapper messageMapper;
    private final TradePaymentMapper paymentMapper;
    private final UserMapper userMapper;
    private final CampusTradeLocationService locationService;
    private final TradePaymentService tradePaymentService;

    /** 当面退还的宽限期：约定时间过后这么久仍未双确认，转管理员处理 */
    @Value("${platform.trade.return-grace-days:3}")
    private long returnGraceDays;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createProposal(Long userId, Long tradeId, ProposalCreateRequest request) {
        Trade trade = requireTrade(tradeId);
        requireParticipant(trade, userId);
        requireCompleted(trade);

        RefundStatus status = RefundStatus.of(trade.getRefundStatus());
        if (status == RefundStatus.COMPLETED) {
            throw new BusinessException("退货已完成，无需再协商");
        }
        if (status == RefundStatus.NEEDS_MANUAL) {
            throw new BusinessException("该退货争议已转管理员处理，暂不能再提方案");
        }
        if (status == RefundStatus.AGREED || status == RefundStatus.MEETING) {
            throw new BusinessException("退货约定已达成，请按约定当面退还");
        }

        // 退款金额允许小于成交价（部分退款），但不能超过成交价；
        // 已到位金额少于成交价时，上限再受已到位金额约束
        if (request.getPrice() == null || request.getPrice().signum() <= 0) {
            throw new BusinessException("请填写退款金额");
        }
        BigDecimal cap = trade.getFinalPrice();
        BigDecimal fundedAmount = tradePaymentService.confirmedAmount(tradeId);
        boolean cappedByFunded = fundedAmount.signum() > 0
                && (cap == null || fundedAmount.compareTo(cap) < 0);
        if (cappedByFunded) {
            cap = fundedAmount;
        }
        if (cap != null && request.getPrice().compareTo(cap) > 0) {
            throw new BusinessException(cappedByFunded
                    ? "退款金额不能超过已支付部分（" + cap + " 元）"
                    : "退款金额不能超过成交价");
        }
        if (request.getCampusLocationId() == null && !StringUtils.hasText(request.getLocationText())) {
            throw new BusinessException("请选择当面退还的校园交易点或填写地点");
        }
        if (request.getCampusLocationId() != null) {
            locationService.getExisting(request.getCampusLocationId());
        }
        if (request.getTradeTimeEnd() != null && request.getTradeTimeEnd().isBefore(request.getTradeTimeStart())) {
            throw new BusinessException("结束时间不能早于开始时间");
        }

        int version = nextVersion(tradeId);
        TradeProposal proposal = new TradeProposal();
        proposal.setTradeId(tradeId);
        proposal.setProposerId(userId);
        proposal.setVersion(version);
        proposal.setPhase(PHASE_RETURN);
        proposal.setPrice(request.getPrice());
        proposal.setCampusLocationId(request.getCampusLocationId());
        proposal.setLocationText(request.getLocationText());
        proposal.setTradeDate(request.getTradeDate());
        proposal.setTradeTimeStart(request.getTradeTimeStart());
        proposal.setTradeTimeEnd(request.getTradeTimeEnd());
        proposal.setMessage(request.getMessage());
        proposal.setStatus(STATUS_PROPOSED);
        proposalMapper.insert(proposal);

        supersedeOthers(tradeId, proposal.getId());

        if (status == null) {
            tradeMapper.update(null, new LambdaUpdateWrapper<Trade>()
                    .eq(Trade::getId, tradeId)
                    .isNull(Trade::getRefundStatus)
                    .set(Trade::getRefundStatus, RefundStatus.NEGOTIATING.name()));
        }
        insertMessage(tradeId, trade.getBuyerId().equals(userId) ? "买家" : "卖家",
                "提出退货方案 v" + version + "：退款 " + request.getPrice() + " 元 / "
                        + request.getTradeDate() + " " + request.getTradeTimeStart()
                        + " / " + describeLocation(proposal));
        return proposal.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void acceptProposal(Long userId, Long tradeId, Long proposalId) {
        Trade trade = requireTrade(tradeId);
        requireParticipant(trade, userId);
        TradeProposal proposal = requireProposal(tradeId, proposalId);
        if (proposal.getProposerId().equals(userId)) {
            throw new BusinessException("不能接受自己提出的退货方案");
        }
        if (!RefundStatus.NEGOTIATING.name().equals(trade.getRefundStatus())) {
            throw new BusinessException("当前不在退货协商阶段");
        }

        int rows = proposalMapper.update(null, new LambdaUpdateWrapper<TradeProposal>()
                .eq(TradeProposal::getId, proposalId)
                .eq(TradeProposal::getStatus, STATUS_PROPOSED)
                .set(TradeProposal::getStatus, STATUS_ACCEPTED));
        if (rows == 0) {
            throw new BusinessException("该方案状态已变更，请刷新后重试");
        }
        supersedeOthers(tradeId, proposalId);

        // 快照退款金额并推进到"已达成约定"，到点后由 refreshReturnStatus 转 MEETING
        tradeMapper.update(null, new LambdaUpdateWrapper<Trade>()
                .eq(Trade::getId, tradeId)
                .set(Trade::getRefundStatus, RefundStatus.AGREED.name())
                .set(Trade::getRefundAmount, proposal.getPrice()));

        insertMessage(tradeId, trade.getBuyerId().equals(userId) ? "买家" : "卖家",
                "接受退货方案，约定退款 " + proposal.getPrice() + " 元，"
                        + proposal.getTradeDate() + " " + proposal.getTradeTimeStart()
                        + " 在" + describeLocation(proposal) + "当面退还");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectProposal(Long userId, Long tradeId, Long proposalId) {
        Trade trade = requireTrade(tradeId);
        requireParticipant(trade, userId);
        TradeProposal proposal = requireProposal(tradeId, proposalId);
        if (proposal.getProposerId().equals(userId)) {
            throw new BusinessException("不能拒绝自己提出的退货方案");
        }
        if (!RefundStatus.NEGOTIATING.name().equals(trade.getRefundStatus())) {
            throw new BusinessException("当前不在退货协商阶段");
        }
        int rows = proposalMapper.update(null, new LambdaUpdateWrapper<TradeProposal>()
                .eq(TradeProposal::getId, proposalId)
                .eq(TradeProposal::getStatus, STATUS_PROPOSED)
                .set(TradeProposal::getStatus, STATUS_REJECTED));
        if (rows == 0) {
            throw new BusinessException("该方案状态已变更，请刷新后重试");
        }
        insertMessage(tradeId, trade.getBuyerId().equals(userId) ? "买家" : "卖家",
                "拒绝退货方案 v" + proposal.getVersion() + "，可继续提出新方案协商");
    }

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

    @Override
    public ReturnNegotiationVO summarize(Trade trade, Long currentUserId) {
        ReturnNegotiationVO vo = new ReturnNegotiationVO();
        RefundStatus status = RefundStatus.of(trade.getRefundStatus());
        vo.setStatus(trade.getRefundStatus());
        vo.setAgreedAmount(trade.getRefundAmount());
        vo.setBuyerConfirmed(Integer.valueOf(1).equals(trade.getRefundBuyerConfirmed()));
        vo.setSellerConfirmed(Integer.valueOf(1).equals(trade.getRefundSellerConfirmed()));

        List<TradeProposal> proposals = listProposals(trade.getId());
        vo.setProposals(toVOs(proposals, trade));
        TradeProposal accepted = proposals.stream()
                .filter(p -> STATUS_ACCEPTED.equals(p.getStatus()))
                .findFirst().orElse(null);
        if (accepted != null) {
            vo.setAgreedMeetAt(LocalDateTime.of(accepted.getTradeDate(), accepted.getTradeTimeStart()));
            vo.setManualDeadline(vo.getAgreedMeetAt().plusDays(returnGraceDays));
        }

        boolean participant = currentUserId != null
                && (trade.getBuyerId().equals(currentUserId) || trade.getSellerId().equals(currentUserId));
        vo.setCanPropose(participant
                && (status == null || status == RefundStatus.NEGOTIATING));
        vo.setCanConfirm(participant && status == RefundStatus.MEETING);
        vo.setHasPendingProposalFromOther(participant && proposals.stream()
                .anyMatch(p -> STATUS_PROPOSED.equals(p.getStatus())
                        && !currentUserId.equals(p.getProposerId())));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void refreshReturnStatus(Trade trade) {
        RefundStatus status = RefundStatus.of(trade.getRefundStatus());
        if (status != RefundStatus.AGREED && status != RefundStatus.MEETING) {
            return;
        }
        TradeProposal accepted = listProposals(trade.getId()).stream()
                .filter(p -> STATUS_ACCEPTED.equals(p.getStatus()))
                .findFirst().orElse(null);
        if (accepted == null) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime meetAt = LocalDateTime.of(accepted.getTradeDate(), accepted.getTradeTimeStart());
        if (status == RefundStatus.AGREED && !meetAt.isAfter(now)) {
            int rows = tradeMapper.update(null, new LambdaUpdateWrapper<Trade>()
                    .eq(Trade::getId, trade.getId())
                    .eq(Trade::getRefundStatus, RefundStatus.AGREED.name())
                    .set(Trade::getRefundStatus, RefundStatus.MEETING.name()));
            if (rows > 0) {
                trade.setRefundStatus(RefundStatus.MEETING.name());
                insertMessage(trade.getId(), "系统",
                        "已到约定时间，请当面退还并由双方确认");
            }
            return;
        }
        if (status == RefundStatus.MEETING && meetAt.plusDays(returnGraceDays).isBefore(now)) {
            int rows = tradeMapper.update(null, new LambdaUpdateWrapper<Trade>()
                    .eq(Trade::getId, trade.getId())
                    .eq(Trade::getRefundStatus, RefundStatus.MEETING.name())
                    .set(Trade::getRefundStatus, RefundStatus.NEEDS_MANUAL.name()));
            if (rows > 0) {
                trade.setRefundStatus(RefundStatus.NEEDS_MANUAL.name());
                insertMessage(trade.getId(), "系统",
                        "退货约定超过 " + returnGraceDays + " 天未完成当面确认，已转管理员处理（不自动退款）");
            }
        }
    }

    // ==================== 内部方法 ====================

    private void confirm(Long tradeId, Long userId, boolean byBuyer) {
        Trade trade = requireTrade(tradeId);
        requireParticipant(trade, userId);
        if (byBuyer && !trade.getBuyerId().equals(userId)) {
            throw new BusinessException(403, "只有买家可以确认已退还");
        }
        if (!byBuyer && !trade.getSellerId().equals(userId)) {
            throw new BusinessException(403, "只有卖家可以确认已收回");
        }
        if (!RefundStatus.MEETING.name().equals(trade.getRefundStatus())) {
            throw new BusinessException("当前没有待确认的当面退还");
        }

        LocalDateTime now = LocalDateTime.now();
        int rows = tradeMapper.update(null, new LambdaUpdateWrapper<Trade>()
                .eq(Trade::getId, tradeId)
                .eq(Trade::getRefundStatus, RefundStatus.MEETING.name())
                .set(byBuyer, Trade::getRefundBuyerConfirmed, 1)
                .set(!byBuyer, Trade::getRefundSellerConfirmed, 1));
        if (rows == 0) {
            throw new BusinessException("退货状态已变更，请刷新后重试");
        }
        insertMessage(tradeId, byBuyer ? "买家" : "卖家",
                byBuyer ? "确认已退还商品" : "确认已收回商品");

        Trade latest = requireTrade(tradeId);
        if (Integer.valueOf(1).equals(latest.getRefundBuyerConfirmed())
                && Integer.valueOf(1).equals(latest.getRefundSellerConfirmed())) {
            int done = tradeMapper.update(null, new LambdaUpdateWrapper<Trade>()
                    .eq(Trade::getId, tradeId)
                    .eq(Trade::getRefundStatus, RefundStatus.MEETING.name())
                    .set(Trade::getRefundStatus, RefundStatus.COMPLETED.name()));
            if (done > 0) {
                // 退款登记生效；实际退款仍由双方线下完成（部分退款只登记协商金额）
                paymentMapper.update(null, new LambdaUpdateWrapper<TradePayment>()
                        .eq(TradePayment::getTradeId, tradeId)
                        .in(TradePayment::getStatus,
                                PaymentStatus.ESCROWED.name(), PaymentStatus.RELEASED.name())
                        .set(TradePayment::getStatus, PaymentStatus.REFUNDED.name())
                        .set(TradePayment::getRefundedAt, now));
                insertMessage(tradeId, "系统", "退货已完成，退款登记生效（"
                        + (latest.getRefundAmount() == null ? "全额" : latest.getRefundAmount() + " 元")
                        + "）；平台不介入资金往来，实际退款以双方当面结清为准");
            }
        }
    }

    private Trade requireTrade(Long tradeId) {
        Trade trade = tradeId == null ? null : tradeMapper.selectById(tradeId);
        if (trade == null) {
            throw new BusinessException("交易不存在");
        }
        return trade;
    }

    private void requireParticipant(Trade trade, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "未登录或登录已过期");
        }
        if (!trade.getBuyerId().equals(userId) && !trade.getSellerId().equals(userId)) {
            throw new BusinessException(403, "无权操作该交易");
        }
    }

    /** 退货建立在已完成交易之上 */
    private void requireCompleted(Trade trade) {
        if (!TradeStatus.COMPLETED.name().equals(trade.getStatus())) {
            throw new BusinessException("交易完成后才能发起退货协商");
        }
    }

    private TradeProposal requireProposal(Long tradeId, Long proposalId) {
        TradeProposal proposal = proposalId == null ? null : proposalMapper.selectById(proposalId);
        if (proposal == null || !proposal.getTradeId().equals(tradeId)
                || !PHASE_RETURN.equals(proposal.getPhase())) {
            throw new BusinessException("退货方案不存在");
        }
        return proposal;
    }

    private int nextVersion(Long tradeId) {
        LambdaQueryWrapper<TradeProposal> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeProposal::getTradeId, tradeId)
                .eq(TradeProposal::getPhase, PHASE_RETURN)
                .orderByDesc(TradeProposal::getVersion)
                .last("LIMIT 1");
        TradeProposal latest = proposalMapper.selectOne(wrapper);
        return latest == null ? 1 : latest.getVersion() + 1;
    }

    private void supersedeOthers(Long tradeId, Long keepId) {
        proposalMapper.update(null, new LambdaUpdateWrapper<TradeProposal>()
                .eq(TradeProposal::getTradeId, tradeId)
                .eq(TradeProposal::getPhase, PHASE_RETURN)
                .eq(TradeProposal::getStatus, STATUS_PROPOSED)
                .ne(TradeProposal::getId, keepId)
                .set(TradeProposal::getStatus, STATUS_SUPERSEDED));
    }

    private List<TradeProposal> listProposals(Long tradeId) {
        LambdaQueryWrapper<TradeProposal> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeProposal::getTradeId, tradeId)
                .eq(TradeProposal::getPhase, PHASE_RETURN)
                .orderByAsc(TradeProposal::getVersion);
        return proposalMapper.selectList(wrapper);
    }

    private List<ReturnProposalVO> toVOs(List<TradeProposal> proposals, Trade trade) {
        if (proposals.isEmpty()) {
            return List.of();
        }
        Set<Long> proposerIds = proposals.stream().map(TradeProposal::getProposerId).collect(Collectors.toSet());
        Map<Long, User> users = new HashSet<>(proposerIds).isEmpty() ? Map.of()
                : userMapper.selectBatchIds(proposerIds).stream()
                        .collect(Collectors.toMap(User::getId, Function.identity()));
        return proposals.stream().map(p -> {
            ReturnProposalVO vo = new ReturnProposalVO();
            vo.setId(p.getId());
            vo.setProposerId(p.getProposerId());
            User proposer = users.get(p.getProposerId());
            vo.setProposerNickname(proposer != null ? proposer.getNickname() : null);
            vo.setProposerIsBuyer(trade.getBuyerId().equals(p.getProposerId()));
            vo.setAmount(p.getPrice());
            vo.setTradeDate(p.getTradeDate());
            vo.setTradeTimeStart(p.getTradeTimeStart());
            vo.setTradeTimeEnd(p.getTradeTimeEnd());
            vo.setCampusLocationId(p.getCampusLocationId());
            vo.setLocationName(resolveLocationName(p.getCampusLocationId()));
            vo.setLocationText(p.getLocationText());
            vo.setMessage(p.getMessage());
            vo.setStatus(p.getStatus());
            vo.setVersion(p.getVersion());
            vo.setCreatedAt(p.getCreatedAt());
            return vo;
        }).toList();
    }

    private String describeLocation(TradeProposal proposal) {
        String name = resolveLocationName(proposal.getCampusLocationId());
        if (StringUtils.hasText(name)) {
            return name;
        }
        return StringUtils.hasText(proposal.getLocationText()) ? proposal.getLocationText() : "约定地点";
    }

    private String resolveLocationName(Long locationId) {
        if (locationId == null) {
            return null;
        }
        CampusTradeLocation location = locationService.getById(locationId);
        return location == null ? null : location.getName();
    }

    private void insertMessage(Long tradeId, String actor, String content) {
        TradeMessage message = new TradeMessage();
        message.setTradeId(tradeId);
        message.setSenderId(null);
        message.setMessageType(TradeMessageType.SYSTEM.name());
        message.setContent(actor + " " + content);
        messageMapper.insert(message);
    }
}
