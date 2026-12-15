package com.example.campus.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.campus.dto.TradePaymentCreateRequest;
import com.example.campus.entity.Trade;
import com.example.campus.entity.TradePayment;
import com.example.campus.vo.TradePaymentSummaryVO;
import com.example.campus.vo.TradePaymentVO;

public interface TradePaymentService extends IService<TradePayment> {

    /** 买家登记一笔支付（声明已按约定付款），等待卖家确认到账 */
    TradePaymentVO declare(Long userId, Long tradeId, TradePaymentCreateRequest request);

    /** 买家发起退款申请（两步退款第一步），可附原因；卖家同意或拒绝 */
    void requestRefund(Long userId, Long tradeId, Long paymentId, String reason);

    /** 对方确认退款完成（平台只登记事实，不代为转账） */
    void confirmRefund(Long userId, Long tradeId, Long paymentId);

    /** 卖家拒绝退款申请（两步退款：买家发起 → 卖家同意或拒绝） */
    void rejectRefund(Long userId, Long tradeId, Long paymentId, String reason);

    /** 放款：交易完成后把担保中的款项标记为已放款给卖家（模拟） */
    void releaseEscrow(Long tradeId);

    /** 是否存在待处理的退款申请：有则暂停超时自动确认，避免争议中自动放款 */
    boolean hasPendingRefund(Long tradeId);

    /** 交易详情页的支付汇总与担保状态 */
    TradePaymentSummaryVO summarize(Trade trade, Long currentUserId);

    /** 已确认支付合计 */
    java.math.BigDecimal confirmedAmount(Long tradeId);

    /** 支付是否已满足完成条件：已确认合计 ≥ 成交价 */
    boolean paymentSatisfied(Trade trade);

    /**
     * 惰性推进两处超时场景，写法与退货协商超时一致（不依赖 @Scheduled）：
     * 1. 退款申请超过宽限期卖家仍未处理 → trade.refund_status=NEEDS_MANUAL；
     * 2. 交易已 EXPIRED 但仍存在已到位的款项 → 同一队列登记，管理员可处理。
     */
    void refreshTimeoutDisputes(Trade trade);

    /** 该交易实际采用（或方案约定）的支付渠道，用于服务费台账留痕 */
    String primaryPayChannel(Trade trade);
}
