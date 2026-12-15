package com.example.campus.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
/**
 * 管理端争议详情（证据包）：把判定所需材料集中返回，
 * 管理员不必再去翻交易详情、支付记录与留言。
 */
@Data
public class AdminDisputeDetailVO {

    private Long tradeId;

    private String tradeNo;

    private String tradeStatus;

    private String refundStatus;

    /** 协商一致的退款金额（管理员可在此基础上下调） */
    private BigDecimal refundAmount;

    /** 成交价 */
    private BigDecimal finalPrice;

    private Long buyerId;

    private String buyerNickname;

    private Long sellerId;

    private String sellerNickname;

    private Boolean buyerConfirmed;

    private Boolean sellerConfirmed;

    private LocalDateTime agreedMeetAt;

    private LocalDateTime manualDeadline;

    /** 退货方案历史（多轮） */
    private List<ReturnProposalVO> returnProposals;

    /** 支付记录（含担保/放款状态与凭证） */
    private List<TradePaymentVO> payments;

    /** 协商留言与系统事件的完整时间线 */
    private List<TradeMessageVO> messages;

    /** 历史裁决记录 */
    private List<DisputeResolutionVO> resolutions;

    /**
     * 当面交割验证记录。这是本证据包里**唯一来自"事件"而非"陈述"**的材料：
     *   - 卖家从未出码 → 他连交付主张都没有行使过；
     *   - 出了码但未核销 → 买家未到场（或卖家没把码给出），单据上看不出交付发生；
     *   - 已核销 → 存在一条只有双方当面的情形下才可能产生的记录。
     * 管理员据此判断"谁主张过、谁没有"，比读双方口头陈述可靠得多。
     */
    private HandoverVO handover;

    /** 卖家累计未履约次数（被裁定退款成立且原因指向未交付） */
    private Integer sellerNoShowCount;

    /** 买家累计未履约次数 */
    private Integer buyerNoShowCount;

    /** 卖家累计争议败诉次数 */
    private Integer sellerDisputeLostCount;

    /** 买家累计争议败诉次数 */
    private Integer buyerDisputeLostCount;
}
