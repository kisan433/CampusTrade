package com.example.campus.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 管理后台首页统计（SRS 22.1 / 计划书阶段 12）。
 * 上半部分是计数卡片，下半部分是 ECharts 图表数据，
 * 全部由数据库实时聚合得出，没有任何写死的示例数据。
 */
@Data
public class AdminStatsVO {

    /** 用户总数 */
    private Long userCount;

    /** 商品总数 */
    private Long productCount;

    /** 在售商品数 */
    private Long onSaleCount;

    /** 待审核商品数 */
    private Long pendingProductCount;

    /** 分类数 */
    private Long categoryCount;

    /** 已完成交易数 */
    private Long completedTradeCount;

    /** 进行中交易数（非终态） */
    private Long ongoingTradeCount;

    /** 待处理举报数 */
    private Long pendingReportCount;

    /** 评价总数 */
    private Long ratingCount;

    /** 已结束交易数（完成/取消/过期/被拒绝），交易成功率的分母 */
    private Long finishedTradeCount;

    /**
     * 交易成功率（%），保留 1 位小数。
     * 口径：已完成 / 已结束。进行中的交易不进分母，
     * 否则刚发起的交易会把成功率稀释成"看起来很差"。
     */
    private BigDecimal successRate;

    /** 商品分类占比，按商品数倒序 */
    private List<CategoryProductStatVO> categoryDistribution;

    /** 近 14 天每日新增交易量，日期连续、缺失补 0 */
    private List<DailyCountStatVO> dailyTradeCounts;

    /** 近 14 天每日新增商品数（SRS 22.1） */
    private List<DailyCountStatVO> dailyProductCounts;

    /** 近 14 天每日新增注册用户数（SRS 22.1 用户增长趋势） */
    private List<DailyCountStatVO> dailyUserCounts;

    /** 平台已结算服务费合计（元） */
    private BigDecimal settledFeeAmount;

    /** 平台待结算服务费合计（元） */
    private BigDecimal pendingFeeAmount;

    /** 待管理员处理的争议数（退货协商超时等） */
    private Long pendingDisputeCount;
}
