package com.example.campus.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 平台服务费台账行（管理端） */
@Data
public class TradeFeeVO {

    private Long id;

    private Long tradeId;

    private String tradeNo;

    private Long sellerId;

    private String sellerNickname;

    private BigDecimal baseAmount;

    private BigDecimal rate;

    private BigDecimal feeAmount;

    private String payChannel;

    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime settledAt;
}
