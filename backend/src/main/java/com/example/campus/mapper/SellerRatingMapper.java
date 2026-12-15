package com.example.campus.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.campus.entity.SellerRating;
import com.example.campus.vo.SellerCreditVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SellerRatingMapper extends BaseMapper<SellerRating> {

    /**
     * 聚合卖家信用（计划书 7.5：平均分与好评率由 SQL 聚合计算，不单独维护统计表）。
     * 只统计 status=1 的评价，被管理员判定违规的不计入。
     * 好评的定义是总体评分 >= 4 星。
     * 无评价时返回全 0 的一行，调用方不需要判空。
     *
     * 完成交易数来自 trade 表而非本表，由 Service 层另行统计，
     * 避免把交易表的查询职责混进评价 Mapper。
     */
    @Select("""
            SELECT COUNT(*)                                              AS rating_count,
                   ROUND(IFNULL(AVG(overall_score), 0), 2)               AS avg_score,
                   ROUND(IFNULL(SUM(overall_score >= 4)
                                / NULLIF(COUNT(*), 0) * 100, 0), 1)      AS good_rate
            FROM seller_rating
            WHERE seller_id = #{sellerId} AND rater_role = 'BUYER' AND status = 1
            """)
    SellerCreditVO selectSellerCredit(@Param("sellerId") Long sellerId);

    /**
     * 聚合用户作为买家收到的信用（卖家写的评价），口径与 selectSellerCredit 一致。
     */
    @Select("""
            SELECT COUNT(*)                                              AS rating_count,
                   ROUND(IFNULL(AVG(overall_score), 0), 2)               AS avg_score,
                   ROUND(IFNULL(SUM(overall_score >= 4)
                                / NULLIF(COUNT(*), 0) * 100, 0), 1)      AS good_rate
            FROM seller_rating
            WHERE buyer_id = #{buyerId} AND rater_role = 'SELLER' AND status = 1
            """)
    SellerCreditVO selectBuyerCredit(@Param("buyerId") Long buyerId);
}
