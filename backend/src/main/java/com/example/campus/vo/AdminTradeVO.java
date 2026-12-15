package com.example.campus.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 管理端交易列表行，买卖双方昵称都带出 */
@Data
public class AdminTradeVO {

    private Long id;

    private String tradeNo;

    private String status;

    /** 退货协商状态；非空表示这笔交易有退货流程，NEEDS_MANUAL 表示需管理员处理 */
    private String refundStatus;

    private Long productId;

    private String productTitle;

    private String buyerNickname;

    private String sellerNickname;

    private BigDecimal price;

    private LocalDate appointmentDate;

    private String appointmentLocation;

    private LocalDateTime createdAt;
}
