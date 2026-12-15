package com.example.campus.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 我的交易列表项。role 表示当前登录用户在这笔交易中的身份，
 * 前端据此分成"我买到的"与"我卖出的"两个视图。
 */
@Data
public class TradeListVO {

    private Long id;

    private String tradeNo;

    private Long productId;

    private String productTitle;

    private String productImage;

    /** 成交价快照；尚未达成一致时为最新一轮提议价 */
    private BigDecimal price;

    /** 见 TradeStatus */
    private String status;

    /** 当前用户身份：BUYER / SELLER */
    private String role;

    /** 交易对方昵称 */
    private String counterpartyNickname;

    /** 预约日期，未达成时为 null */
    private LocalDate appointmentDate;

    /** 预约地点，未达成时为 null */
    private String appointmentLocation;

    private LocalDateTime createdAt;
}
