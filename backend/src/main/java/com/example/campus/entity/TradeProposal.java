package com.example.campus.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 交易方案：多轮协商中的某一轮正式提议。
 * 历史方案必须完整保留（SRS 12），由 UNIQUE(trade_id, version) 兜住。
 */
@Data
@TableName("trade_proposal")
public class TradeProposal {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tradeId;

    /** 提议者ID */
    private Long proposerId;

    private BigDecimal price;

    /** 预设校园交易点ID，与 locationText 二选一或并存 */
    private Long campusLocationId;

    /** 自定义地点说明，SRS 15 允许自定义但应提示选择公共场所 */
    private String locationText;

    private LocalDate tradeDate;

    private LocalTime tradeTimeStart;

    private LocalTime tradeTimeEnd;

    private String message;

    /** 约定的支付渠道，见 PaymentChannel；为空表示未约定 */
    private String payChannel;

    /** 约定的付款时机，见 PayTiming */
    private String payTiming;

    /** 约定的定金或订金金额；为空表示全款 */
    private BigDecimal depositAmount;

    /** 见 ProposalStatus */
    private String status;

    /** 第几轮方案，从 1 递增 */
    private Integer version;

    /** 协商阶段：TRADE=购买协商，RETURN=退货协商（复用同一套多轮方案机制） */
    private String phase;

    private LocalDateTime createdAt;
}
