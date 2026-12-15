package com.example.campus.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 交易支付记录。一笔交易可以有多笔（定金 → 尾款），所以独立成表。
 * 平台是「模拟担保」形态：不代收资金，但完整记录支付声明、收款确认与退款登记。
 */
@Data
@TableName("trade_payment")
public class TradePayment {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tradeId;

    private Long payerId;

    private Long payeeId;

    /** 见 PaymentType：EARNEST/DEPOSIT/BALANCE/FULL/OTHER */
    private String payType;

    /** 见 PaymentChannel */
    private String payChannel;

    private BigDecimal amount;

    /** 第三方交易单号，弱校验用 */
    private String thirdPartyNo;

    private String voucherUrl;

    private String remark;

    /** 见 PaymentStatus */
    private String status;

    private LocalDateTime declaredAt;

    private LocalDateTime confirmedAt;

    private Long confirmedBy;

    private Long refundRequestedBy;

    private LocalDateTime refundRequestedAt;

    /** 退款申请原因（两步退款：买家发起 → 卖家同意/拒绝） */
    private String refundReason;

    /** 卖家拒绝退款的时间与理由 */
    private LocalDateTime refundRejectedAt;

    private String refundRejectedReason;

    private LocalDateTime refundedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
