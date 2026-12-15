package com.example.campus.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 卖家信用（SRS 10.3）。
 *
 * ratingCount / avgScore / goodRate 由 SellerRatingMapper 的聚合查询填充；
 * sellerId / nickname / avatar / completedTrades 由 Service 层补齐，
 * 因为完成交易数来自 trade 表而不是评价表。
 */
@Data
public class SellerCreditVO {

    private Long sellerId;

    private String nickname;

    private String avatar;

    /** 综合评分，无评价时为 0 */
    private BigDecimal avgScore;

    /** 评价数量 */
    private Integer ratingCount;

    /** 已完成交易数 */
    private Integer completedTrades;

    /** 好评率百分比，好评定义为总体评分 >= 4 星 */
    private BigDecimal goodRate;
}
