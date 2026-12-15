package com.example.campus.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 退货协商汇总，结构与购买协商对称：
 * 多轮方案 → 接受 → 到点当面退还 → 双确认完成。
 */
@Data
public class ReturnNegotiationVO {

    /** 见 RefundStatus；从未发起过退货时为 null */
    private String status;

    /** 协商一致的退款金额（可为部分退款） */
    private BigDecimal agreedAmount;

    /** 到点当面退还的约定时间（取已接受方案） */
    private LocalDateTime agreedMeetAt;

    /** 超过这个时间仍未双确认则转管理员处理 */
    private LocalDateTime manualDeadline;

    private Boolean buyerConfirmed;

    private Boolean sellerConfirmed;

    /** 当前用户能否提出新一轮退货方案 */
    private Boolean canPropose;

    /** 当前用户能否确认当面退还 */
    private Boolean canConfirm;

    /** 是否存在由对方提出、等待当前用户处理的方案 */
    private Boolean hasPendingProposalFromOther;

    private List<ReturnProposalVO> proposals;
}
