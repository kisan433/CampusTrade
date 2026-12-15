package com.example.campus.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 单笔支付记录。canXxx 由后端按身份与状态算出，前端不必重实现规则 */
@Data
public class TradePaymentVO {

    private Long id;

    private Long payerId;

    private String payerNickname;

    private Long payeeId;

    private String payeeNickname;

    /** 支付类型：EARNEST/DEPOSIT/BALANCE/FULL/OTHER 与中文标签 */
    private String payType;

    private String payTypeLabel;

    private String payChannel;

    private String payChannelLabel;

    private BigDecimal amount;

    private String thirdPartyNo;

    private String voucherUrl;

    private String remark;

    /** 见 PaymentStatus */
    private String status;

    private LocalDateTime declaredAt;

    private LocalDateTime confirmedAt;

    private LocalDateTime refundRequestedAt;

    /** 退款申请原因与卖家拒绝信息 */
    private String refundReason;

    private LocalDateTime refundRejectedAt;

    private String refundRejectedReason;

    private LocalDateTime refundedAt;

    /** 买家发起退款申请（两步退款第一步） */
    private Boolean canRequestRefund;

    /** 卖家处理退款申请：同意或拒绝 */
    private Boolean canReviewRefund;
}
