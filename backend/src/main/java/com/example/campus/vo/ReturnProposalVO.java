package com.example.campus.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** 一轮退货方案：金额（可部分退款）、当面退还的时间与地点 */
@Data
public class ReturnProposalVO {

    private Long id;

    private Long proposerId;

    private String proposerNickname;

    private Boolean proposerIsBuyer;

    /** 本轮提出的退款金额 */
    private BigDecimal amount;

    private LocalDate tradeDate;

    private LocalTime tradeTimeStart;

    private LocalTime tradeTimeEnd;

    private Long campusLocationId;

    private String locationName;

    private String locationText;

    /** 退货说明 */
    private String message;

    /** PROPOSED / ACCEPTED / REJECTED / SUPERSEDED */
    private String status;

    private Integer version;

    private LocalDateTime createdAt;
}
