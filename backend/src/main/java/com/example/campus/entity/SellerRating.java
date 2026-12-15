package com.example.campus.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 交易互评。COMPLETED 后买卖双方可互相评价（rater_role 区分评价人），
 * UNIQUE(trade_id, rater_role) 从数据库层防刷分（计划书 7.4）。
 */
@Data
@TableName("seller_rating")
public class SellerRating {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tradeId;

    private Long sellerId;

    /** 交易买家 ID */
    private Long buyerId;

    /** 评价人角色：BUYER=买家评卖家，SELLER=卖家评买家 */
    private String raterRole;

    /** 总体评分 1~5 */
    private Integer overallScore;

    /** 商品描述真实性 1~5，卖家评买家时为空 */
    private Integer descriptionScore;

    /** 沟通态度 1~5 */
    private Integer communicationScore;

    /** 守时履约 1~5 */
    private Integer punctualityScore;

    private String content;

    /** 1=正常, 0=管理员判定违规（不计入评分聚合） */
    private Integer status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
