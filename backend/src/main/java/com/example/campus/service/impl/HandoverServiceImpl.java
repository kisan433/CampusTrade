package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.campus.dto.HandoverRedeemRequest;
import com.example.campus.entity.Trade;
import com.example.campus.entity.TradeHandover;
import com.example.campus.entity.TradeMessage;
import com.example.campus.entity.User;
import com.example.campus.enums.HandoverStatus;
import com.example.campus.enums.NotificationType;
import com.example.campus.enums.TradeMessageType;
import com.example.campus.enums.TradeStatus;
import com.example.campus.exception.BusinessException;
import com.example.campus.mapper.TradeHandoverMapper;
import com.example.campus.mapper.TradeMapper;
import com.example.campus.mapper.TradeMessageMapper;
import com.example.campus.mapper.UserMapper;
import com.example.campus.service.HandoverService;
import com.example.campus.service.NotificationService;
import com.example.campus.vo.HandoverCodeVO;
import com.example.campus.vo.HandoverVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 当面交割验证实现。
 *
 * 三条安全底线：
 *   1. **码只存哈希**：用 BCrypt 存 codeHash，明文只在出码响应里返回一次，
 *      平台不提供任何"查询交割码"的接口；
 *   2. **限次防爆破**：6 位码空间只有 90 万种，因此限制单条记录的核销失败次数，
 *      超过即锁定，避免被脚本穷举；
 *   3. **照片只收本站路径**：与图片识别一致，resolve + normalize 后必须仍在上传目录内，
 *      既防路径穿越，也避免把外部 URL 存进来变成 SSRF 跳板。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HandoverServiceImpl implements HandoverService {

    /** 交割码只允许在"已到预约时间"之后生成，避免提前出码被截图外传 */
    private static final Set<String> ISSUABLE_STATUS = Set.of(
            TradeStatus.RESERVED.name(), TradeStatus.MEETING.name());

    /** 单条记录允许的核销失败次数；超过后该码作废，必须由卖家重新生成 */
    private static final int MAX_FAILED_ATTEMPTS = 5;

    private static final int MAX_PHOTOS = 3;

    private static final String ROLE_BUYER = "BUYER";
    private static final String ROLE_SELLER = "SELLER";

    private final TradeHandoverMapper handoverMapper;
    private final TradeMapper tradeMapper;
    private final TradeMessageMapper messageMapper;
    private final UserMapper userMapper;
    private final NotificationService notificationService;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;

    /** 与 FileServiceImpl / AiAssistServiceImpl 保持一致：先转绝对路径再 normalize */
    @org.springframework.beans.factory.annotation.Value("${upload.path}")
    private String uploadPath;

    // ==================== 出码（卖家） ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HandoverCodeVO issueCode(Long userId, Long tradeId) {
        Trade trade = requireTrade(tradeId);
        requireRole(trade, userId, ROLE_SELLER, "只有卖家可以生成交割码");
        requireIssuable(trade);

        TradeHandover existing = findByTradeId(tradeId);
        if (existing != null && HandoverStatus.REDEEMED.name().equals(existing.getStatus())) {
            throw new BusinessException("买家已完成核销，无需再次生成交割码");
        }

        String code = randomCode();
        String codeHash = passwordEncoder.encode(code);
        LocalDateTime now = LocalDateTime.now();

        if (existing == null) {
            TradeHandover handover = new TradeHandover();
            handover.setTradeId(tradeId);
            handover.setCodeHash(codeHash);
            handover.setCodeVersion(1);
            handover.setGeneratedBy(userId);
            handover.setGeneratedAt(now);
            handover.setFailedAttempts(0);
            handover.setStatus(HandoverStatus.ISSUED.name());
            try {
                handoverMapper.insert(handover);
            } catch (DuplicateKeyException e) {
                // UNIQUE(trade_id) 兜底：并发下两个出码请求只有一个能插入成功
                throw new BusinessException("交割码已生成，请刷新后重试");
            }
        } else {
            // 轮换：递增版本并覆盖哈希，旧码立即失效；未核销前的失败次数一并清零
            int rows = handoverMapper.update(null, new LambdaUpdateWrapper<TradeHandover>()
                    .eq(TradeHandover::getId, existing.getId())
                    .eq(TradeHandover::getCodeVersion, existing.getCodeVersion())
                    .set(TradeHandover::getCodeHash, codeHash)
                    .set(TradeHandover::getCodeVersion, existing.getCodeVersion() + 1)
                    .set(TradeHandover::getGeneratedBy, userId)
                    .set(TradeHandover::getGeneratedAt, now)
                    .set(TradeHandover::getFailedAttempts, 0)
                    .set(TradeHandover::getStatus, HandoverStatus.ISSUED.name()));
            if (rows == 0) {
                throw new BusinessException("交割码已变更，请刷新后重试");
            }
            existing.setCodeVersion(existing.getCodeVersion() + 1);
            existing.setGeneratedAt(now);
            existing.setStatus(HandoverStatus.ISSUED.name());
        }

        insertMessage(tradeId, "卖家已生成交割码，请在当面交接时出示给买家核销");

        HandoverCodeVO vo = new HandoverCodeVO();
        vo.setCode(code);
        vo.setCodeVersion(existing == null ? 1 : existing.getCodeVersion());
        vo.setGeneratedAt(now);
        vo.setNotice("请当面出示给买家核销。此码只显示这一次，请勿通过聊天或截图发送——"
                + "它既是交割凭证，也是买家到场后才能拿到的凭据。");
        return vo;
    }

    // ==================== 核销（买家） ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HandoverVO redeem(Long userId, Long tradeId, HandoverRedeemRequest request) {
        Trade trade = requireTrade(tradeId);
        requireRole(trade, userId, ROLE_BUYER, "只有买家可以核销交割码");
        requireIssuable(trade);

        TradeHandover handover = findByTradeId(tradeId);
        if (handover == null) {
            throw new BusinessException("卖家还没有生成交割码，请先向卖家索取");
        }
        if (HandoverStatus.REDEEMED.name().equals(handover.getStatus())) {
            throw new BusinessException("该交易已完成交割核销");
        }
        if (handover.getFailedAttempts() != null && handover.getFailedAttempts() >= MAX_FAILED_ATTEMPTS) {
            throw new BusinessException("交割码错误次数过多已锁定，请让卖家重新生成");
        }

        String code = request.getCode() == null ? "" : request.getCode().trim();
        if (!passwordEncoder.matches(code, handover.getCodeHash())) {
            // 条件更新累加失败次数：并发尝试也不会把计数写丢
            handoverMapper.update(null, new LambdaUpdateWrapper<TradeHandover>()
                    .eq(TradeHandover::getId, handover.getId())
                    .setSql("failed_attempts = failed_attempts + 1"));
            int left = MAX_FAILED_ATTEMPTS - ((handover.getFailedAttempts() == null ? 0 : handover.getFailedAttempts()) + 1);
            throw new BusinessException(left > 0
                    ? "交割码不正确，还可尝试 " + left + " 次"
                    : "交割码错误次数过多已锁定，请让卖家重新生成");
        }

        List<String> photoUrls = normalizePhotoUrls(request.getPhotoUrls());
        LocalDateTime now = LocalDateTime.now();

        // 条件更新置位：状态必须是 ISSUED，保证同一份交割只被核销一次
        int rows = handoverMapper.update(null, new LambdaUpdateWrapper<TradeHandover>()
                .eq(TradeHandover::getId, handover.getId())
                .eq(TradeHandover::getStatus, HandoverStatus.ISSUED.name())
                .set(TradeHandover::getRedeemedBy, userId)
                .set(TradeHandover::getRedeemedAt, now)
                .set(TradeHandover::getRedeemLat, request.getLatitude())
                .set(TradeHandover::getRedeemLng, request.getLongitude())
                .set(TradeHandover::getBuyerRemark, blankToNull(request.getRemark()))
                .set(TradeHandover::getPhotoUrls, writePhotos(photoUrls))
                .set(TradeHandover::getStatus, HandoverStatus.REDEEMED.name()));
        if (rows == 0) {
            throw new BusinessException("交割码状态已变更，请刷新后重试");
        }

        insertMessage(tradeId, "买家已当面核销交割码，交割事件成立（这是交易完成的必要凭据）");
        String locationNote = request.getLatitude() != null && request.getLongitude() != null
                ? "（含位置记录）" : "";
        notificationService.notify(trade.getSellerId(), NotificationType.TRADE_HANDOVER.name(),
                "买家已核销交割码", "交易 " + trade.getTradeNo() + " 的买家已当面核销交割码"
                        + locationNote + "，请确认交付后完成交易",
                "TRADE", tradeId);

        // 必须回查一次：上面用的是条件更新（update wrapper），
        // 内存里的 handover 仍是核销前的快照，直接拿它组装会返回旧状态，
        // 让前端以为核销没成功。这与 confirm() 里更新后再查的做法一致。
        return toVO(findByTradeId(tradeId), trade, userId);
    }

    // ==================== 查询 ====================

    @Override
    public HandoverVO detail(Long userId, Long tradeId) {
        Trade trade = requireTrade(tradeId);
        // 交割凭证只有交易双方可见：管理员走争议证据包，其他人一律拿不到
        if (!trade.getBuyerId().equals(userId) && !trade.getSellerId().equals(userId)) {
            throw new BusinessException(403, "只有交易双方可以查看交割记录");
        }
        TradeHandover handover = findByTradeId(tradeId);
        return handover == null ? null : toVO(handover, trade, userId);
    }

    @Override
    public boolean hasVerifiedHandover(Long tradeId) {
        LambdaQueryWrapper<TradeHandover> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeHandover::getTradeId, tradeId)
                .eq(TradeHandover::getStatus, HandoverStatus.REDEEMED.name());
        return handoverMapper.selectCount(wrapper) > 0;
    }

    // ==================== 内部工具 ====================

    /** 交割只能发生在预约日期当天及之后（含宽限期内），提前出码没有意义 */
    private void requireIssuable(Trade trade) {
        TradeStatus status = TradeStatus.of(trade.getStatus());
        if (status == null || !ISSUABLE_STATUS.contains(status.name())) {
            throw new BusinessException("当前交易状态不能进行交割验证（需已达成预约）");
        }
    }

    private Trade requireTrade(Long tradeId) {
        Trade trade = tradeId == null ? null : tradeMapper.selectById(tradeId);
        if (trade == null) {
            throw new BusinessException("交易不存在");
        }
        return trade;
    }

    /** 角色校验：交割码只能卖家出、只能买家核销，防止双方互换角色钻空子 */
    private void requireRole(Trade trade, Long userId, String expected, String message) {
        Long actual = ROLE_BUYER.equals(expected) ? trade.getBuyerId() : trade.getSellerId();
        if (!actual.equals(userId)) {
            throw new BusinessException(403, message);
        }
    }

    private TradeHandover findByTradeId(Long tradeId) {
        LambdaQueryWrapper<TradeHandover> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeHandover::getTradeId, tradeId);
        return handoverMapper.selectOne(wrapper);
    }

    /** 6 位数字码，首位非 0，空间 90 万种；配合失败次数限制足以挡住穷举 */
    private String randomCode() {
        return String.valueOf(ThreadLocalRandom.current().nextInt(100000, 1000000));
    }

    private void insertMessage(Long tradeId, String content) {
        TradeMessage message = new TradeMessage();
        message.setTradeId(tradeId);
        message.setSenderId(null);
        message.setMessageType(TradeMessageType.SYSTEM.name());
        message.setContent(content);
        message.setRelatedProposalId(null);
        messageMapper.insert(message);
    }

    /**
     * 照片只接受本站 /uploads/ 路径：resolve + normalize 后必须仍在上传目录内。
     * 与 AiAssistServiceImpl 的处理保持一致，既防路径穿越也防 SSRF。
     */
    private List<String> normalizePhotoUrls(List<String> photos) {
        if (photos == null || photos.isEmpty()) {
            return List.of();
        }
        Path uploadDir = Paths.get(uploadPath).toAbsolutePath().normalize();
        return photos.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .peek(url -> {
                    if (!url.startsWith("/uploads/")) {
                        throw new BusinessException("交接照片只接受本站上传的图片");
                    }
                    String filename = url.substring("/uploads/".length());
                    Path target = uploadDir.resolve(filename).normalize();
                    if (!target.startsWith(uploadDir)) {
                        throw new BusinessException("非法的图片路径");
                    }
                })
                .limit(MAX_PHOTOS)
                .toList();
    }

    private String writePhotos(List<String> photos) {
        if (photos.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(photos);
        } catch (Exception e) {
            log.warn("交接照片序列化失败: {}", e.getMessage());
            return null;
        }
    }

    private List<String> readPhotos(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            log.warn("交接照片反序列化失败: {}", e.getMessage());
            return List.of();
        }
    }

    private HandoverVO toVO(TradeHandover handover, Trade trade, Long userId) {
        boolean redeemed = HandoverStatus.REDEEMED.name().equals(handover.getStatus());
        boolean isBuyer = trade.getBuyerId().equals(userId);
        boolean isSeller = trade.getSellerId().equals(userId);
        boolean statusIssuable = ISSUABLE_STATUS.contains(trade.getStatus());

        HandoverVO vo = new HandoverVO();
        vo.setId(handover.getId());
        vo.setTradeId(handover.getTradeId());
        vo.setStatus(handover.getStatus());
        vo.setCodeVersion(handover.getCodeVersion());
        vo.setGeneratedAt(handover.getGeneratedAt());
        vo.setRedeemedAt(handover.getRedeemedAt());
        vo.setBuyerRemark(handover.getBuyerRemark());
        vo.setPhotoUrls(readPhotos(handover.getPhotoUrls()));
        vo.setLocationCaptured(handover.getRedeemLat() != null && handover.getRedeemLng() != null);
        vo.setVerified(redeemed);

        if (handover.getRedeemedBy() != null) {
            User redeemer = userMapper.selectById(handover.getRedeemedBy());
            vo.setRedeemedByNickname(redeemer == null ? null : redeemer.getNickname());
        }

        // 卖家可出码：状态可交割且尚未被核销
        vo.setCanIssueCode(isSeller && statusIssuable && !redeemed);
        // 买家可核销：卖家已出码、状态可交割且尚未核销
        vo.setCanRedeem(isBuyer && statusIssuable && !redeemed);
        return vo;
    }

    private String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    /** 供地图距离校验等后续扩展使用；当前保留坐标原值，不做围栏判定 */
    @SuppressWarnings("unused")
    private BigDecimal scale(BigDecimal value) {
        return value == null ? null : value.setScale(7, java.math.RoundingMode.HALF_UP);
    }
}
