package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.campus.dto.TradePaymentCreateRequest;
import com.example.campus.entity.Trade;
import com.example.campus.entity.TradeMessage;
import com.example.campus.entity.TradePayment;
import com.example.campus.entity.TradeProposal;
import com.example.campus.entity.User;
import com.example.campus.enums.PaymentChannel;
import com.example.campus.enums.PaymentStatus;
import com.example.campus.enums.PaymentType;
import com.example.campus.enums.ProposalStatus;
import com.example.campus.enums.RefundStatus;
import com.example.campus.enums.TradeMessageType;
import com.example.campus.enums.TradeStatus;
import com.example.campus.exception.BusinessException;
import com.example.campus.mapper.TradeMapper;
import com.example.campus.mapper.TradeMessageMapper;
import com.example.campus.mapper.TradePaymentMapper;
import com.example.campus.mapper.TradeProposalMapper;
import com.example.campus.mapper.UserMapper;
import com.example.campus.service.TradeFeeService;
import com.example.campus.service.TradePaymentService;
import com.example.campus.vo.TradePaymentSummaryVO;
import com.example.campus.vo.TradePaymentVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 交易支付记录（模拟担保形态）。
 *
 * 平台不代收真实资金：买家按方案约定在支付宝/微信/银行卡等线上渠道付款，
 * 然后在这里登记"我已付款"，登记即视为模拟支付网关确认，款项进入担保流程（模拟）。
 * 交易完成的条件之一是已到位金额不少于成交价，这样"钱货两清"在平台里才有据可查。
 * 本项目不接受现金交易，因此不存在"线下当面收款"的分支。
 */
@Service
@RequiredArgsConstructor
public class TradePaymentServiceImpl extends ServiceImpl<TradePaymentMapper, TradePayment>
        implements TradePaymentService {

    private final TradeMapper tradeMapper;
    private final TradeProposalMapper proposalMapper;
    private final TradeMessageMapper messageMapper;
    private final UserMapper userMapper;
    private final TradeFeeService tradeFeeService;

    /** 退款申请的宽限期：买家发起后这么久卖家仍未处理，转管理员处理 */
    @Value("${platform.trade.refund-review-grace-days:3}")
    private long refundReviewGraceDays;

    // ==================== 写入 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TradePaymentVO declare(Long userId, Long tradeId, TradePaymentCreateRequest request) {
        Trade trade = requireTrade(tradeId);
        requireParticipant(trade, userId);
        if (!trade.getBuyerId().equals(userId)) {
            throw new BusinessException(403, "只有买家可以登记支付");
        }
        requirePayable(trade);

        PaymentType type = PaymentType.of(request.getPayType());
        if (type == null) {
            throw new BusinessException("支付类型不合法");
        }
        PaymentChannel channel = PaymentChannel.of(request.getPayChannel());
        if (channel == null) {
            throw new BusinessException("支付渠道不合法");
        }
        TradePayment payment = new TradePayment();
        payment.setTradeId(tradeId);
        payment.setPayerId(userId);
        payment.setPayeeId(trade.getSellerId());
        payment.setPayType(type.name());
        payment.setPayChannel(channel.name());
        payment.setAmount(request.getAmount());
        payment.setThirdPartyNo(trimToNull(request.getThirdPartyNo()));
        payment.setVoucherUrl(normalizeVoucher(request.getVoucherUrl()));
        payment.setRemark(trimToNull(request.getRemark()));
        // 闲鱼式担保：线上付款由支付机构确认，钱先进平台担保账户；
        // 本项目没有真实网关，用"登记即视为模拟网关确认"来对齐这条流程
        payment.setStatus(PaymentStatus.ESCROWED.name());
        payment.setDeclaredAt(LocalDateTime.now());
        payment.setConfirmedAt(LocalDateTime.now());
        this.save(payment);

        insertMessage(tradeId, "买家已付款 " + payment.getAmount() + " 元（" + channel.getLabel()
                + "），款项进入平台担保（模拟）");
        return toVO(payment, trade, userId, loadNicknames(List.of(payment)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void requestRefund(Long userId, Long tradeId, Long paymentId, String reason) {
        Trade trade = requireTrade(tradeId);
        TradePayment payment = requirePayment(tradeId, paymentId);
        requireParticipant(trade, userId);
        // 退款申请只能由付款方发起：收款方发起后没有任何一方能确认
        // （确认退款要求"收款方操作且不能是申请人"），这笔支付会被永久卡在
        // REFUND_REQUESTED，并连带阻塞自动确认收货与担保放款。
        if (!payment.getPayerId().equals(userId)) {
            throw new BusinessException(403, "只有付款方可以申请退款");
        }
        if (!PaymentStatus.ESCROWED.name().equals(payment.getStatus())) {
            throw new BusinessException("只有款项已进入担保的支付可以申请退款");
        }

        int rows = this.baseMapper.update(null, new LambdaUpdateWrapper<TradePayment>()
                .eq(TradePayment::getId, payment.getId())
                .eq(TradePayment::getStatus, payment.getStatus())
                .set(TradePayment::getStatus, PaymentStatus.REFUND_REQUESTED.name())
                .set(TradePayment::getRefundRequestedBy, userId)
                .set(TradePayment::getRefundRequestedAt, LocalDateTime.now())
                .set(TradePayment::getRefundReason, StringUtils.hasText(reason) ? reason.trim() : null));
        if (rows == 0) {
            throw new BusinessException("支付状态已变更，请刷新后重试");
        }

        insertMessage(tradeId, (trade.getBuyerId().equals(userId) ? "买家" : "卖家")
                + "发起退款申请（" + payment.getAmount() + " 元）"
                + (StringUtils.hasText(reason) ? "，原因：" + reason.trim() : "") + "，等待卖家处理");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectRefund(Long userId, Long tradeId, Long paymentId, String reason) {
        Trade trade = requireTrade(tradeId);
        TradePayment payment = requirePayment(tradeId, paymentId);
        requireParticipant(trade, userId);
        if (!payment.getPayeeId().equals(userId)) {
            throw new BusinessException(403, "只有卖家可以处理退款申请");
        }
        if (!PaymentStatus.REFUND_REQUESTED.name().equals(payment.getStatus())) {
            throw new BusinessException("该笔支付没有待处理的退款申请");
        }

        int rows = this.baseMapper.update(null, new LambdaUpdateWrapper<TradePayment>()
                .eq(TradePayment::getId, payment.getId())
                .eq(TradePayment::getStatus, PaymentStatus.REFUND_REQUESTED.name())
                .set(TradePayment::getStatus, PaymentStatus.ESCROWED.name())
                .set(TradePayment::getRefundRejectedAt, LocalDateTime.now())
                .set(TradePayment::getRefundRejectedReason,
                        StringUtils.hasText(reason) ? reason.trim() : null));
        if (rows == 0) {
            throw new BusinessException("支付状态已变更，请刷新后重试");
        }

        insertMessage(tradeId, "卖家拒绝了退款申请"
                + (StringUtils.hasText(reason) ? "，理由：" + reason.trim() : "")
                + "；如仍有异议可通过举报反馈");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmRefund(Long userId, Long tradeId, Long paymentId) {
        Trade trade = requireTrade(tradeId);
        TradePayment payment = requirePayment(tradeId, paymentId);
        requireParticipant(trade, userId);
        if (!PaymentStatus.REFUND_REQUESTED.name().equals(payment.getStatus())) {
            throw new BusinessException("该笔支付没有待确认的退款登记");
        }
        if (userId.equals(payment.getRefundRequestedBy())) {
            throw new BusinessException("退款登记需要由对方确认");
        }
        if (!payment.getPayeeId().equals(userId)) {
            throw new BusinessException(403, "只有卖家可以同意退款");
        }

        int rows = this.baseMapper.update(null, new LambdaUpdateWrapper<TradePayment>()
                .eq(TradePayment::getId, payment.getId())
                .eq(TradePayment::getStatus, PaymentStatus.REFUND_REQUESTED.name())
                .set(TradePayment::getStatus, PaymentStatus.REFUNDED.name())
                .set(TradePayment::getRefundedAt, LocalDateTime.now()));
        if (rows == 0) {
            throw new BusinessException("支付状态已变更，请刷新后重试");
        }

        insertMessage(tradeId, "退款已完成登记（" + payment.getAmount()
                + " 元）；平台不介入资金往来，实际退款以双方线下转账为准");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void releaseEscrow(Long tradeId) {
        // 交易完成后把担保中的款项标记为已放款给卖家（模拟放款动作）
        this.baseMapper.update(null, new LambdaUpdateWrapper<TradePayment>()
                .eq(TradePayment::getTradeId, tradeId)
                .eq(TradePayment::getStatus, PaymentStatus.ESCROWED.name())
                .set(TradePayment::getStatus, PaymentStatus.RELEASED.name()));
    }

    @Override
    public boolean hasPendingRefund(Long tradeId) {
        return listByTrade(tradeId).stream()
                .anyMatch(p -> PaymentStatus.REFUND_REQUESTED.name().equals(p.getStatus()));
    }

    // ==================== 查询 ====================

    @Override
    public TradePaymentSummaryVO summarize(Trade trade, Long currentUserId) {
        List<TradePayment> payments = listByTrade(trade.getId());
        Map<Long, User> users = loadNicknames(payments);

        BigDecimal declared = sum(payments, PaymentStatus.DECLARED);
        // 已到位的钱＝担保中 + 已放款（放款是交易完成之后的状态）
        BigDecimal funded = payments.stream()
                .filter(p -> PaymentStatus.of(p.getStatus()) != null
                        && PaymentStatus.of(p.getStatus()).isFunded())
                .map(TradePayment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal confirmed = funded;
        BigDecimal payable = trade.getFinalPrice();
        BigDecimal outstanding = null;
        if (payable != null) {
            outstanding = payable.subtract(confirmed);
            if (outstanding.signum() < 0) {
                outstanding = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            }
        }

        TradePaymentSummaryVO vo = new TradePaymentSummaryVO();
        vo.setPayableAmount(payable);
        vo.setConfirmedAmount(confirmed);
        vo.setDeclaredAmount(declared);
        vo.setOutstandingAmount(outstanding);
        vo.setPaymentSatisfied(payable != null && confirmed.compareTo(payable) >= 0);
        vo.setEstimatedFee(tradeFeeService.estimate(payable));
        vo.setFeeRule(tradeFeeService.ruleText());
        vo.setPayments(payments.stream().map(p -> toVO(p, trade, currentUserId, users)).toList());
        // 超时自动确认的截止时间与退款状态：前端据此提示，后端据此决定是否暂停自动确认
        vo.setAutoConfirmAt(trade.getExpireAt());
        vo.setPendingRefund(hasPendingRefund(trade.getId()));

        applyEscrowState(vo, trade, confirmed);
        return vo;
    }

    @Override
    public BigDecimal confirmedAmount(Long tradeId) {
        // 完成判定用的是"已到位的钱"：担保中 + 已放款
        return listByTrade(tradeId).stream()
                .filter(p -> PaymentStatus.of(p.getStatus()) != null
                        && PaymentStatus.of(p.getStatus()).isFunded())
                .map(TradePayment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public boolean paymentSatisfied(Trade trade) {
        if (trade == null || trade.getFinalPrice() == null) {
            return false;
        }
        return confirmedAmount(trade.getId()).compareTo(trade.getFinalPrice()) >= 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void refreshTimeoutDisputes(Trade trade) {
        if (trade == null) {
            return;
        }
        RefundStatus current = RefundStatus.of(trade.getRefundStatus());
        // 已有结论、或已经在管理员队列里就不再重复推进；
        // 已达成退货约定的（AGREED/MEETING）也不打断，避免覆盖双方已经谈好的安排
        if (current != null && current != RefundStatus.NEGOTIATING) {
            return;
        }

        // 场景一：买家发起退款申请后超过宽限期，卖家仍未同意或拒绝 → 转管理员
        LocalDateTime reviewDeadline = LocalDateTime.now().minusDays(refundReviewGraceDays);
        TradePayment overdue = listByTrade(trade.getId()).stream()
                .filter(p -> PaymentStatus.REFUND_REQUESTED.name().equals(p.getStatus()))
                .filter(p -> p.getRefundRequestedAt() != null
                        && p.getRefundRequestedAt().isBefore(reviewDeadline))
                .findFirst()
                .orElse(null);
        if (overdue != null) {
            escalateToManual(trade, "退款申请（" + overdue.getAmount() + " 元）超过 "
                    + refundReviewGraceDays + " 天未处理，已转管理员处理");
            return;
        }

        // 场景二：交易已过期，但钱已经到位（担保中/已放款）且没人结清
        // → 进同一个队列登记，由管理员联系双方核对处理
        if (TradeStatus.EXPIRED.name().equals(trade.getStatus())
                && confirmedAmount(trade.getId()).signum() > 0) {
            escalateToManual(trade, "交易已过期但仍存在已到位的款项，已转管理员登记处理");
        }
    }

    /** 条件更新进管理员队列：并发下只有第一个请求能推进成功，不会重复留言 */
    private void escalateToManual(Trade trade, String reason) {
        LambdaUpdateWrapper<Trade> wrapper = new LambdaUpdateWrapper<Trade>()
                .eq(Trade::getId, trade.getId())
                .set(Trade::getRefundStatus, RefundStatus.NEEDS_MANUAL.name());
        if (trade.getRefundStatus() == null) {
            wrapper.isNull(Trade::getRefundStatus);
        } else {
            wrapper.eq(Trade::getRefundStatus, trade.getRefundStatus());
        }
        if (tradeMapper.update(null, wrapper) > 0) {
            trade.setRefundStatus(RefundStatus.NEEDS_MANUAL.name());
            insertMessage(trade.getId(), "系统：" + reason);
        }
    }

    @Override
    public String primaryPayChannel(Trade trade) {
        List<TradePayment> payments = listByTrade(trade.getId());
        return payments.stream()
                .filter(p -> PaymentStatus.ESCROWED.name().equals(p.getStatus())
                        || PaymentStatus.RELEASED.name().equals(p.getStatus()))
                .map(TradePayment::getPayChannel)
                .findFirst()
                .orElseGet(() -> agreedChannel(trade));
    }

    // ==================== 内部方法 ====================

    private void applyEscrowState(TradePaymentSummaryVO vo, Trade trade, BigDecimal confirmed) {
        TradeStatus status = TradeStatus.of(trade.getStatus());
        if (confirmed.signum() <= 0) {
            vo.setEscrowStatus("NONE");
            return;
        }
        if (TradeStatus.COMPLETED.name().equals(trade.getStatus())) {
            vo.setEscrowStatus("RELEASED");
            vo.setEscrowTip("担保资金已放行给卖家（本项目为模拟担保，平台不实际代收资金）");
            return;
        }
        if (status != null && status.isFinal()) {
            vo.setEscrowStatus("NEEDS_MANUAL");
            vo.setEscrowTip("交易未完成但存在已确认的支付，平台不介入资金，请双方线下协商或通过举报反馈");
            return;
        }
        vo.setEscrowStatus("IN_ESCROW");
        vo.setEscrowTip("资金已进入平台担保流程（模拟），交易完成并经双方确认后放行给卖家");
    }

    /** 取已接受方案里约定的支付渠道；没有约定时返回 null */
    private String agreedChannel(Trade trade) {
        LambdaQueryWrapper<TradeProposal> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradeProposal::getTradeId, trade.getId())
                .eq(TradeProposal::getStatus, ProposalStatus.ACCEPTED.name())
                .orderByDesc(TradeProposal::getVersion)
                .last("LIMIT 1");
        TradeProposal proposal = proposalMapper.selectOne(wrapper);
        return proposal == null ? null : proposal.getPayChannel();
    }

    private List<TradePayment> listByTrade(Long tradeId) {
        LambdaQueryWrapper<TradePayment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TradePayment::getTradeId, tradeId)
                .orderByAsc(TradePayment::getDeclaredAt)
                .orderByAsc(TradePayment::getId);
        return this.list(wrapper);
    }

    private BigDecimal sum(List<TradePayment> payments, PaymentStatus status) {
        return payments.stream()
                .filter(p -> status.name().equals(p.getStatus()))
                .map(TradePayment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private Map<Long, User> loadNicknames(List<TradePayment> payments) {
        Set<Long> userIds = new HashSet<>();
        payments.forEach(p -> {
            userIds.add(p.getPayerId());
            userIds.add(p.getPayeeId());
        });
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
    }

    private TradePaymentVO toVO(TradePayment payment, Trade trade, Long currentUserId, Map<Long, User> users) {
        TradePaymentVO vo = new TradePaymentVO();
        vo.setId(payment.getId());
        vo.setPayerId(payment.getPayerId());
        User payer = users.get(payment.getPayerId());
        vo.setPayerNickname(payer != null ? payer.getNickname() : null);
        vo.setPayeeId(payment.getPayeeId());
        User payee = users.get(payment.getPayeeId());
        vo.setPayeeNickname(payee != null ? payee.getNickname() : null);
        vo.setPayType(payment.getPayType());
        PaymentType type = PaymentType.of(payment.getPayType());
        vo.setPayTypeLabel(type == null ? payment.getPayType() : type.getLabel());
        vo.setPayChannel(payment.getPayChannel());
        PaymentChannel channel = PaymentChannel.of(payment.getPayChannel());
        vo.setPayChannelLabel(channel == null ? payment.getPayChannel() : channel.getLabel());
        vo.setAmount(payment.getAmount());
        vo.setThirdPartyNo(payment.getThirdPartyNo());
        vo.setVoucherUrl(payment.getVoucherUrl());
        vo.setRemark(payment.getRemark());
        vo.setStatus(payment.getStatus());
        vo.setDeclaredAt(payment.getDeclaredAt());
        vo.setConfirmedAt(payment.getConfirmedAt());
        vo.setRefundRequestedAt(payment.getRefundRequestedAt());
        vo.setRefundedAt(payment.getRefundedAt());
        vo.setRefundReason(payment.getRefundReason());
        vo.setRefundRejectedAt(payment.getRefundRejectedAt());
        vo.setRefundRejectedReason(payment.getRefundRejectedReason());

        boolean me = currentUserId != null;
        // 退款由买家发起：款项已进入担保（ESCROWED）才给出申请入口
        vo.setCanRequestRefund(me
                && payment.getPayerId().equals(currentUserId)
                && PaymentStatus.ESCROWED.name().equals(payment.getStatus()));
        vo.setCanReviewRefund(me
                && payment.getPayeeId().equals(currentUserId)
                && PaymentStatus.REFUND_REQUESTED.name().equals(payment.getStatus()));
        return vo;
    }

    private Trade requireTrade(Long tradeId) {
        Trade trade = tradeId == null ? null : tradeMapper.selectById(tradeId);
        if (trade == null) {
            throw new BusinessException("交易不存在");
        }
        return trade;
    }

    private TradePayment requirePayment(Long tradeId, Long paymentId) {
        TradePayment payment = paymentId == null ? null : this.getById(paymentId);
        if (payment == null || !payment.getTradeId().equals(tradeId)) {
            throw new BusinessException("支付记录不存在");
        }
        return payment;
    }

    private void requireParticipant(Trade trade, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "未登录或登录已过期");
        }
        if (!trade.getBuyerId().equals(userId) && !trade.getSellerId().equals(userId)) {
            throw new BusinessException(403, "无权操作该交易");
        }
    }

    /** 只有方案达成（已生成预约）之后才涉及付款 */
    private void requirePayable(Trade trade) {
        String status = trade.getStatus();
        if (TradeStatus.RESERVED.name().equals(status) || TradeStatus.MEETING.name().equals(status)) {
            return;
        }
        TradeStatus current = TradeStatus.of(status);
        if (current != null && current.isFinal()) {
            throw new BusinessException("交易已结束，不能再登记支付");
        }
        throw new BusinessException("双方就方案达成一致后才能登记支付");
    }

    private void insertMessage(Long tradeId, String content) {
        TradeMessage message = new TradeMessage();
        message.setTradeId(tradeId);
        message.setSenderId(null);
        message.setMessageType(TradeMessageType.SYSTEM.name());
        message.setContent(content);
        messageMapper.insert(message);
    }

    private String normalizeVoucher(String voucherUrl) {
        if (!StringUtils.hasText(voucherUrl)) {
            return null;
        }
        String trimmed = voucherUrl.trim();
        if (!trimmed.startsWith("/uploads/")) {
            throw new BusinessException("支付凭证地址不合法，请重新上传");
        }
        return trimmed;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
