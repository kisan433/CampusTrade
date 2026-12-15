package com.example.campus.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 一条卖家评价（SRS 10.3）。优先展示最近评价，排序由 Service 控制。
 */
@Data
public class RatingVO {

    private Long id;

    private Long tradeId;

    private Long sellerId;

    private Long buyerId;

    /** 评价人角色：BUYER=买家评卖家，SELLER=卖家评买家 */
    private String raterRole;

    /** 评价人昵称（rater_role=BUYER 时为买家） */
    private String buyerNickname;

    private String buyerAvatar;

    /** 评价人昵称（rater_role=SELLER 时为卖家） */
    private String sellerNickname;

    private String sellerAvatar;

    private Integer overallScore;

    private Integer descriptionScore;

    private Integer communicationScore;

    private Integer punctualityScore;

    private String content;

    private LocalDateTime createdAt;
}
