package com.example.campus.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 交易的支付与担保汇总。
 * 完成判定：已确认支付金额合计 ≥ 成交价，并且买卖双方都完成交付/收货确认。
 */
@Data
public class TradePaymentSummaryVO {

    /** 应付总额＝成交价快照；方案未接受时为 null */
    private BigDecimal payableAmount;

    /** 收款方已确认的支付合计 */
    private BigDecimal confirmedAmount;

    /** 已声明但尚未被确认的支付合计 */
    private BigDecimal declaredAmount;

    /** 还差多少未确认 */
    private BigDecimal outstandingAmount;

    /** 支付是否已满足完成条件 */
    private Boolean paymentSatisfied;

    /**
     * 担保状态：NONE / IN_ESCROW / RELEASED / NEEDS_MANUAL。
     * 尚未登记任何支付时为 NONE。
     */
    private String escrowStatus;

    /** 担保状态说明文案（已写明"模拟"） */
    private String escrowTip;

    /** 预估平台服务费，成交后按此生成台账 */
    private BigDecimal estimatedFee;

    /** 计费规则说明，前端直接展示 */
    private String feeRule;

    /** 超时自动确认收货的截止时间（面交 3 天），前端据此提示"逾期将自动确认" */
    private java.time.LocalDateTime autoConfirmAt;

    /** 是否存在待卖家处理的退款申请（有则暂停自动确认，避免争议中自动放款） */
    private Boolean pendingRefund;

    private List<TradePaymentVO> payments;
}
