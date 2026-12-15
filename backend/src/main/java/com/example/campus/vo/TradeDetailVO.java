package com.example.campus.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 交易协商详情，驱动核心页面 TradeDetail.vue。
 *
 * 末尾的 canXxx 标志由后端依据状态机与当前用户身份算出，
 * 让前端不必自己重实现业务规则。这只是展示便利——
 * 每个写接口在后端仍会独立重新校验（计划书 17.4）。
 */
@Data
public class TradeDetailVO {

    private Long id;

    private String tradeNo;

    /** 见 TradeStatus */
    private String status;

    /** 成交价快照，达成一致前为 null */
    private BigDecimal finalPrice;

    private Long currentProposalId;

    private LocalDateTime expireAt;

    private LocalDateTime createdAt;

    /** 当前登录用户在本交易中的身份：BUYER / SELLER */
    private String role;

    // ---- 商品摘要 ----
    private Long productId;
    private String productTitle;
    private BigDecimal productPrice;
    private String productCondition;
    private String productImage;

    // ---- 双方 ----
    private Long buyerId;
    private String buyerNickname;
    private String buyerAvatar;

    /** 卖家含信用数据，买家可在协商过程中随时查看 */
    private SellerCreditVO seller;

    // ---- 双确认 ----
    private Integer buyerConfirmed;
    private LocalDateTime buyerConfirmedAt;
    private Integer sellerConfirmed;
    private LocalDateTime sellerConfirmedAt;

    /**
     * 当面交割验证：卖家出码、买家当面核销。
     * 这是交易完成的**硬门槛**——没有已核销的交割记录时，即使双方都点了确认也不允许完成，
     * 因此它解决的是"双方都只声明、管理员无从裁定"的问题。无记录时为 null。
     */
    private HandoverVO handover;

    /**
     * 当前用户此刻能否点"确认收货/确认交付"。
     * 与 {@code canConfirm} 的区别：这里额外要求**交割已核销**，
     * 让前端在核销前就把确认按钮置灰并给出原因，而不是点下去才报错。
     */
    private Boolean canConfirmNow;

    /** 交割尚未核销时的提示文案，供前端解释为什么确认按钮不可点 */
    private String confirmBlockedReason;

    /** 完整协商历史，按 version 升序 */
    private List<ProposalVO> proposals;

    /** 沟通与系统消息，按时间升序 */
    private List<TradeMessageVO> messages;

    /** 预约，未达成时为 null */
    private AppointmentVO appointment;

    /** 本交易的评价，尚未评价时为 null */
    private RatingVO rating;

    // ---- 当前用户可执行的动作 ----
    /** 能否继续提出新方案 */
    private Boolean canPropose;

    /** 能否取消交易 */
    private Boolean canCancel;

    /** 当前用户是否还有一个未完成的确认动作待执行 */
    private Boolean canConfirm;

    /** 当前用户（买家）能否评价卖家 */
    private Boolean canRate;

    /** 是否存在一个由对方提出、等待当前用户响应的方案 */
    private Boolean hasPendingProposalFromOther;

    /** 能否加急提醒对方：交易未结束时都可以，冷却期内仍为 true，由 nextUrgeAllowedAt 控制按钮禁用 */
    private Boolean canUrge;

    /** 加急冷却结束时间；不在冷却期时为 null（表示现在就能加急） */
    private LocalDateTime nextUrgeAllowedAt;

    /** 单次加急后的冷却时长（分钟） */
    private Integer urgeCooldownMinutes;

    // ---- 支付与担保（模拟担保形态：平台不代收资金，只做记录与确认） ----
    /** 支付汇总与逐笔记录 */
    private TradePaymentSummaryVO paymentSummary;

    /** 卖家收款方式（脱敏）；只有交易进入 RESERVED 后对该笔交易的买家可见，其他情况为空列表 */
    private List<PaymentAccountVO> sellerPaymentAccounts;

    /** 当前用户此刻能否登记支付：进入 RESERVED 之后、且交易未结束 */
    private Boolean canDeclarePayment;

    /** 退货协商：交易完成后买家可发起，走与购买一致的多轮协商 + 当面退还双确认 */
    private ReturnNegotiationVO returnNegotiation;
}
