package com.example.campus.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 一轮交易方案。协商时间线上的一个节点。
 * 历史方案全部返回给前端，由 version 正序展示（SRS 12）。
 */
@Data
public class ProposalVO {

    private Long id;

    private Long tradeId;

    private Long proposerId;

    private String proposerNickname;

    /** 提议者是否为买家，前端据此区分左右气泡 */
    private Boolean proposerIsBuyer;

    private BigDecimal price;

    private Long campusLocationId;

    /** 预设交易点名称 */
    private String locationName;

    /** 自定义地点说明 */
    private String locationText;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate tradeDate;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime tradeTimeStart;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime tradeTimeEnd;

    private String message;

    /** 约定的支付渠道与文案，供前端在方案卡片上展示 */
    private String payChannel;

    private String payChannelLabel;

    /** 约定的付款时机与文案 */
    private String payTiming;

    private String payTimingLabel;

    /** 定金或订金金额，为空表示全款 */
    private BigDecimal depositAmount;

    /** 见 ProposalStatus */
    private String status;

    /** 第几轮 */
    private Integer version;

    private LocalDateTime createdAt;
}
