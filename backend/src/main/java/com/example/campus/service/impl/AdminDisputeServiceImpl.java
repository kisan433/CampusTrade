package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.campus.dto.RefundResolutionRequest;
import com.example.campus.entity.Trade;
import com.example.campus.entity.TradeDisputeResolution;
import com.example.campus.entity.TradeHandover;
import com.example.campus.entity.TradeMessage;
import com.example.campus.entity.TradePayment;
import com.example.campus.entity.User;
import com.example.campus.enums.DisputeConclusion;
import com.example.campus.enums.DisputeExtraAction;
import com.example.campus.enums.HandoverStatus;
import com.example.campus.enums.PaymentStatus;
import com.example.campus.enums.RefundStatus;
import com.example.campus.enums.TradeMessageType;
import com.example.campus.exception.BusinessException;
import com.example.campus.mapper.TradeDisputeResolutionMapper;
import com.example.campus.mapper.TradeHandoverMapper;
import com.example.campus.mapper.TradeMapper;
import com.example.campus.mapper.TradeMessageMapper;
import com.example.campus.mapper.TradePaymentMapper;
import com.example.campus.mapper.UserMapper;
import com.example.campus.service.AdminDisputeService;
import com.example.campus.service.ReturnRefundService;
import com.example.campus.service.TradePaymentService;
import com.example.campus.service.UserService;
import com.example.campus.service.UserStatsService;
import com.example.campus.vo.AdminDisputeDetailVO;
import com.example.campus.vo.DisputeResolutionVO;
import com.example.campus.vo.HandoverVO;
import com.example.campus.vo.TradeMessageVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminDisputeServiceImpl implements AdminDisputeService {

    private final TradeMapper tradeMapper;
    private final TradePaymentMapper paymentMapper;
    private final TradeMessageMapper messageMapper;
    private final TradeDisputeResolutionMapper resolutionMapper;
    private final TradeHandoverMapper handoverMapper;
    private final UserMapper userMapper;
    private final ReturnRefundService returnRefundService;
    private final TradePaymentService tradePaymentService;
    private final UserService userService;
    private final UserStatsService userStatsService;
    private final ObjectMapper objectMapper;

    @Override
    public AdminDisputeDetailVO detail(Long tradeId) {
        Trade trade = requireTrade(tradeId);
        AdminDisputeDetailVO vo = new AdminDisputeDetailVO();
        vo.setTradeId(trade.getId());
        vo.setTradeNo(trade.getTradeNo());
        vo.setTradeStatus(trade.getStatus());
        vo.setRefundStatus(trade.getRefundStatus());
        vo.setRefundAmount(trade.getRefundAmount());
        vo.setFinalPrice(trade.getFinalPrice());
        vo.setBuyerId(trade.getBuyerId());
        vo.setSellerId(trade.getSellerId());
        vo.setBuyerConfirmed(Integer.valueOf(1).equals(trade.getRefundBuyerConfirmed()));
        vo.setSellerConfirmed(Integer.valueOf(1).equals(trade.getRefundSellerConfirmed()));

        Map<Long, User> users = userMapper.selectBatchIds(Set.of(trade.getBuyerId(), trade.getSellerId()))
                .stream().collect(Collectors.toMap(User::getId, Function.identity()));
        User buyer = users.get(trade.getBuyerId());
        User seller = users.get(trade.getSellerId());
        vo.setBuyerNickname(buyer != null ? buyer.getNickname() : null);
        vo.setSellerNickname(seller != null ? seller.getNickname() : null);

        // 证据包：全部复用已有查询，避免管理端再拼一套逻辑
        var negotiation = returnRefundService.summarize(trade, null);
        vo.setReturnProposals(negotiation.getProposals());
        vo.setAgreedMeetAt(negotiation.getAgreedMeetAt());
        vo.setManualDeadline(negotiation.getManualDeadline());
        vo.setPayments(tradePaymentService.summarize(trade, null).getPayments());
        vo.setMessages(listMessages(tradeId));
        vo.setResolutions(listResolutions(tradeId));

        // 交割验证：证据包里唯一来自"事件"而非"陈述"的材料。
        // 管理员据此判断谁行使过交付主张、谁没有，比口头陈述可靠。
        TradeHandover handover = findHandover(tradeId);
        if (handover != null) {
            vo.setHandover(toHandoverVO(handover));
        }

        // 双方履约统计：单笔争议往往证不出惯犯，只有把历史摊开才看得出模式
        if (buyer != null) {
            vo.setBuyerNoShowCount(buyer.getNoShowCount());
            vo.setBuyerDisputeLostCount(buyer.getDisputeLostCount());
        }
        if (seller != null) {
            vo.setSellerNoShowCount(seller.getNoShowCount());
            vo.setSellerDisputeLostCount(seller.getDisputeLostCount());
        }
        return vo;
    }

    /**
     * 管理端视角的交割视图：与交易详情不同，这里**不隐藏任何字段**——
     * 核销人、核销时间、备注、照片、位置标记全部给出，管理员需要据此核对。
     * 但仍然不回显交割码本身（库里只有哈希）。
     */
    private HandoverVO toHandoverVO(TradeHandover handover) {
        HandoverVO vo = new HandoverVO();
        vo.setId(handover.getId());
        vo.setTradeId(handover.getTradeId());
        vo.setStatus(handover.getStatus());
        vo.setCodeVersion(handover.getCodeVersion());
        vo.setGeneratedAt(handover.getGeneratedAt());
        vo.setRedeemedAt(handover.getRedeemedAt());
        vo.setBuyerRemark(handover.getBuyerRemark());
        vo.setLocationCaptured(handover.getRedeemLat() != null && handover.getRedeemLng() != null);
        vo.setVerified(HandoverStatus.REDEEMED.name().equals(handover.getStatus()));
        vo.setPhotoUrls(readPhotos(handover.getPhotoUrls()));
        if (handover.getRedeemedBy() != null) {
            User redeemer = userMapper.selectById(handover.getRedeemedBy());
            vo.setRedeemedByNickname(redeemer == null ? null : redeemer.getNickname());
        }
        // 管理端不做写操作，动作标志一律 false，避免前端误渲染出按钮
        vo.setCanIssueCode(false);
        vo.setCanRedeem(false);
        return vo;
    }

    private TradeHandover findHandover(Long tradeId) {
        LambdaQueryWrapper<TradeHandover> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeHandover::getTradeId, tradeId);
        return handoverMapper.selectOne(wrapper);
    }

    private List<String> readPhotos(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DisputeResolutionVO resolve(Long tradeId, Long handlerId, RefundResolutionRequest request) {
        Trade trade = requireTrade(tradeId);
        RefundStatus before = RefundStatus.of(trade.getRefundStatus());
        if (before != RefundStatus.NEEDS_MANUAL) {
            throw new BusinessException("该交易当前不在待管理员处理状态");
        }
        DisputeConclusion conclusion = DisputeConclusion.of(request.getConclusion());
        if (conclusion == null) {
            throw new BusinessException("裁决结论不合法");
        }
        DisputeExtraAction extraAction = DisputeExtraAction.of(request.getExtraAction());
        if (extraAction == null) {
            throw new BusinessException("附加处置不合法");
        }

        BigDecimal decidedAmount = trade.getRefundAmount();
        String after;
        switch (conclusion) {
            case REFUND_APPROVED -> {
                // 管理员可下调退款金额（支持部分退款裁定）
                BigDecimal amount = request.getRefundAmount() != null
                        ? request.getRefundAmount() : trade.getRefundAmount();
                if (amount == null || amount.signum() <= 0) {
                    throw new BusinessException("请填写裁定退款金额");
                }
                if (trade.getFinalPrice() != null && amount.compareTo(trade.getFinalPrice()) > 0) {
                    throw new BusinessException("裁定退款金额不能超过成交价");
                }
                updateRefundStatus(tradeId, RefundStatus.COMPLETED.name(), amount);
                // 退款登记生效；实际退款由双方线下完成
                paymentMapper.update(null, new LambdaUpdateWrapper<TradePayment>()
                        .eq(TradePayment::getTradeId, tradeId)
                        .in(TradePayment::getStatus, PaymentStatus.ESCROWED.name(),
                                PaymentStatus.RELEASED.name())
                        .set(TradePayment::getStatus, PaymentStatus.REFUNDED.name())
                        .set(TradePayment::getRefundedAt, LocalDateTime.now()));
                decidedAmount = amount;
                after = RefundStatus.COMPLETED.name();
                insertMessage(tradeId, "管理员裁定退款成立，退款金额 " + amount + " 元；理由：" + request.getReason());
            }
            case REFUND_REJECTED -> {
                updateRefundStatus(tradeId, RefundStatus.REJECTED.name(), null);
                // 驳回即视为交易正常：担保中的款项放行给卖家，避免钱永远挂在担保里
                paymentMapper.update(null, new LambdaUpdateWrapper<TradePayment>()
                        .eq(TradePayment::getTradeId, tradeId)
                        .eq(TradePayment::getStatus, PaymentStatus.ESCROWED.name())
                        .set(TradePayment::getStatus, PaymentStatus.RELEASED.name()));
                after = RefundStatus.REJECTED.name();
                insertMessage(tradeId, "管理员裁定退款不成立，担保款项放行给卖家；理由：" + request.getReason());
            }
            case BACK_TO_NEGOTIATION -> {
                updateRefundStatus(tradeId, RefundStatus.NEGOTIATING.name(), null);
                after = RefundStatus.NEGOTIATING.name();
                insertMessage(tradeId, "管理员认为证据不足，退回双方继续协商；说明：" + request.getReason());
            }
            default -> throw new BusinessException("裁决结论不合法");
        }

        applyExtraAction(trade, handlerId, extraAction);

        TradeDisputeResolution resolution = new TradeDisputeResolution();
        resolution.setTradeId(tradeId);
        resolution.setHandlerId(handlerId);
        resolution.setConclusion(conclusion.name());
        resolution.setRefundAmount(decidedAmount);
        resolution.setReason(request.getReason());
        resolution.setExtraAction(extraAction.name());
        resolution.setRefundStatusBefore(before.name());
        resolution.setRefundStatusAfter(after);
        resolutionMapper.insert(resolution);

        // 裁定结论回写履约统计：单笔争议往往证不出谁在撒谎，
        // 累计计数才能让"同一个人反复出现在同类争议里"这种模式被看见。
        Long loserId = switch (conclusion) {
            // 裁定退款成立 = 认定买家主张成立，不利方是卖家
            case REFUND_APPROVED -> trade.getSellerId();
            // 裁定退款不成立 = 认定买家主张不成立，不利方是买家
            case REFUND_REJECTED -> trade.getBuyerId();
            // 证据不足退回协商，不作不利认定
            case BACK_TO_NEGOTIATION -> null;
        };
        userStatsService.recordDisputeResolved(trade.getBuyerId(), trade.getSellerId(), loserId);

        // 未履约单独统计：裁定买家主张成立、且交割**从未被核销**，
        // 意味着卖家主张过交付（点过确认）却拿不出核销记录，计入未履约。
        if (conclusion == DisputeConclusion.REFUND_APPROVED && !hasVerifiedHandover(tradeId)) {
            userStatsService.recordNoShow(trade.getSellerId());
        }

        return toVO(resolution, userMapper.selectById(handlerId));
    }

    private boolean hasVerifiedHandover(Long tradeId) {
        LambdaQueryWrapper<TradeHandover> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeHandover::getTradeId, tradeId)
                .eq(TradeHandover::getStatus, HandoverStatus.REDEEMED.name());
        return handoverMapper.selectCount(wrapper) > 0;
    }

    @Override
    public long countPending() {
        LambdaQueryWrapper<Trade> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Trade::getRefundStatus, RefundStatus.NEEDS_MANUAL.name());
        return tradeMapper.selectCount(wrapper);
    }

    // ==================== 内部方法 ====================

    private void updateRefundStatus(Long tradeId, String status, BigDecimal amount) {
        int rows = tradeMapper.update(null, new LambdaUpdateWrapper<Trade>()
                .eq(Trade::getId, tradeId)
                .eq(Trade::getRefundStatus, RefundStatus.NEEDS_MANUAL.name())
                .set(Trade::getRefundStatus, status)
                .set(amount != null, Trade::getRefundAmount, amount));
        if (rows == 0) {
            throw new BusinessException("争议状态已变更，请刷新后重试");
        }
    }

    /** 附加处置失败不影响已经做出的裁决，只记一条留言说明 */
    private void applyExtraAction(Trade trade, Long handlerId, DisputeExtraAction action) {
        Long target = switch (action) {
            case DISABLE_BUYER -> trade.getBuyerId();
            case DISABLE_SELLER -> trade.getSellerId();
            case NONE -> null;
        };
        if (target == null) {
            return;
        }
        try {
            userService.updateStatusForAdmin(handlerId, target, 0);
            insertMessage(trade.getId(), "管理员附加处置：已禁用相关账号（用户 " + target + "）");
        } catch (BusinessException e) {
            insertMessage(trade.getId(), "附加处置未生效（" + e.getMessage() + "），裁决本身已记录");
        }
    }

    private Trade requireTrade(Long tradeId) {
        Trade trade = tradeId == null ? null : tradeMapper.selectById(tradeId);
        if (trade == null) {
            throw new BusinessException("交易不存在");
        }
        return trade;
    }

    private List<TradeMessageVO> listMessages(Long tradeId) {
        LambdaQueryWrapper<TradeMessage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeMessage::getTradeId, tradeId)
                .orderByAsc(TradeMessage::getCreatedAt)
                .orderByAsc(TradeMessage::getId);
        List<TradeMessage> messages = messageMapper.selectList(wrapper);
        if (messages.isEmpty()) {
            return List.of();
        }
        Set<Long> senderIds = messages.stream().map(TradeMessage::getSenderId)
                .filter(Objects::nonNull).collect(Collectors.toCollection(HashSet::new));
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

    private List<DisputeResolutionVO> listResolutions(Long tradeId) {
        LambdaQueryWrapper<TradeDisputeResolution> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeDisputeResolution::getTradeId, tradeId)
                .orderByAsc(TradeDisputeResolution::getCreatedAt);
        List<TradeDisputeResolution> list = resolutionMapper.selectList(wrapper);
        if (list.isEmpty()) {
            return List.of();
        }
        Set<Long> handlerIds = list.stream().map(TradeDisputeResolution::getHandlerId)
                .collect(Collectors.toSet());
        Map<Long, User> handlers = userMapper.selectBatchIds(handlerIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        return list.stream().map(r -> toVO(r, handlers.get(r.getHandlerId()))).toList();
    }

    private DisputeResolutionVO toVO(TradeDisputeResolution resolution, User handler) {
        DisputeResolutionVO vo = new DisputeResolutionVO();
        vo.setId(resolution.getId());
        vo.setConclusion(resolution.getConclusion());
        vo.setRefundAmount(resolution.getRefundAmount());
        vo.setReason(resolution.getReason());
        vo.setExtraAction(resolution.getExtraAction());
        vo.setRefundStatusBefore(resolution.getRefundStatusBefore());
        vo.setRefundStatusAfter(resolution.getRefundStatusAfter());
        vo.setHandlerId(resolution.getHandlerId());
        vo.setHandlerNickname(handler != null ? handler.getNickname() : null);
        vo.setCreatedAt(resolution.getCreatedAt());
        return vo;
    }

    private void insertMessage(Long tradeId, String content) {
        TradeMessage message = new TradeMessage();
        message.setTradeId(tradeId);
        message.setSenderId(null);
        message.setMessageType(TradeMessageType.SYSTEM.name());
        message.setContent(content);
        messageMapper.insert(message);
    }
}
