package com.example.campus.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 平台服务费台账。平台对每笔成交按成交额收费（本项目不接受现金交易，无免收情形）。
 * 平台不接触资金，因此只记应付与结算状态，不做钱包余额。
 */
@Data
@TableName("trade_fee")
public class TradeFee {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tradeId;

    private Long sellerId;

    /** 计费基数＝成交价快照 */
    private BigDecimal baseAmount;

    private BigDecimal rate;

    private BigDecimal feeAmount;

    /** 交易实际采用的支付渠道 */
    private String payChannel;

    /** 见 FeeStatus */
    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime settledAt;
}
