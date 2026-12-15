package com.example.campus.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 交易：一次买卖双方围绕某商品的完整协商过程。
 * 取代旧版一次性下单的 orders 表。
 */
@Data
@TableName("trade")
public class Trade {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String tradeNo;

    private Long productId;

    private Long buyerId;

    private Long sellerId;

    /** 当前有效方案ID，接受方案时回填 */
    private Long currentProposalId;

    /**
     * 成交价快照。SRS 18 要求交易记录保存最终成交价格，
     * 不能跟随商品当前标价变化，也不能直接信任前端提交的金额。
     */
    private BigDecimal finalPrice;

    /** 见 TradeStatus */
    private String status;

    private LocalDateTime expireAt;

    /** 买家确认收到: 1=已确认 */
    private Integer buyerConfirmed;

    private LocalDateTime buyerConfirmedAt;

    /** 卖家确认交付: 1=已确认 */
    private Integer sellerConfirmed;

    private LocalDateTime sellerConfirmedAt;

    /** 退货协商状态，见 RefundStatus */
    private String refundStatus;

    /** 协商一致的退款金额，可小于成交价（部分退款） */
    private BigDecimal refundAmount;

    /** 当面退还双确认：买家确认已退还 / 卖家确认已收回 */
    private Integer refundBuyerConfirmed;

    private Integer refundSellerConfirmed;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
