package com.example.campus.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理端评价列表行。
 *
 * 比公开的 RatingVO 多带出评价人与被评价人两端昵称、交易单号和违规状态，
 * 管理员在一张表里就能判断该不该处理，不必再点进交易详情。
 */
@Data
public class AdminRatingVO {

    private Long id;

    private Long tradeId;

    private String tradeNo;

    /** BUYER=买家评卖家，SELLER=卖家评买家 */
    private String raterRole;

    private String raterNickname;

    /** 被评价人昵称：raterRole 为 BUYER 时是卖家，否则是买家 */
    private String targetNickname;

    private Long sellerId;

    private Long buyerId;

    private Integer overallScore;

    private Integer descriptionScore;

    private Integer communicationScore;

    private Integer punctualityScore;

    private String content;

    /** 1=正常, 0=管理员判定违规（不计入评分聚合） */
    private Integer status;

    private LocalDateTime createdAt;
}
