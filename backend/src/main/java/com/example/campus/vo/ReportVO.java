package com.example.campus.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 管理端举报列表行，目标对象摘要一并带出便于管理员判断 */
@Data
public class ReportVO {

    private Long id;

    private String reportType;

    private String status;

    private String reason;

    private String description;

    private Long reporterId;

    private String reporterNickname;

    private Long productId;

    private String productTitle;

    private Long tradeId;

    private String tradeNo;

    private Long ratingId;

    private Long handlerId;

    private String handlerNickname;

    private String handleResult;

    private LocalDateTime handledAt;

    private LocalDateTime createdAt;

    // ---- 被举报人与其历史被举报情况 ----

    /**
     * 被举报人ID。
     * 举报表只记 productId / tradeId / ratingId，不记"被举报的是谁"，
     * 因此这里按类型反推：商品的卖家、评价的被评价人、交易中举报人的对手方。
     */
    private Long targetUserId;

    private String targetNickname;

    /**
     * 该被举报人**在本平台累计被举报的次数**（含本条）。
     *
     * 这是识别惯犯的关键信号：单次举报往往证明不了什么，
     * 但"同一个人反复被不同买家举报同样的事"是可用的模式证据。
     * 原本管理员要认定这一点只能自己翻历史举报，视图里没有聚合。
     */
    private Long targetReportedCount;
}
