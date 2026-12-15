package com.example.campus.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端商品详情（SRS 24「查看商品详细信息」）。
 *
 * 商品属性字段直接继承买家侧的 ProductDetailVO，前端沿用同一套字段名；
 * 额外补齐审核判断真正需要的信息：卖家账号状态与信用、分类与交易点是否可用、
 * 该商品的交易与举报记录。管理员不必再切到用户管理、举报管理来回翻。
 *
 * 与买家侧详情不同，本 VO 只在 /api/admin/products/** 返回，且不触发浏览量自增。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminProductDetailVO extends ProductDetailVO {

    /** 最后修改时间：判断卖家是否在送审前临时改过内容 */
    private LocalDateTime updatedAt;

    /** 分类状态: 1=启用, 0=停用。停用分类下的商品不应放行 */
    private Integer categoryStatus;

    /** 关联的校园交易点，格式「校区 · 名称（区域）」；卖家未选择时为 null */
    private String campusName;

    /** 交易点状态: 1=启用, 0=停用 */
    private Integer campusStatus;

    /** 卖家账号信息（账号、手机号、状态、注册时间），结构上不含密码 */
    private AdminUserVO sellerAccount;

    /** 卖家在售商品数 */
    private Integer sellerOnSaleCount;

    /** 卖家待审核商品数，用于识别批量刷屏式发布 */
    private Integer sellerPendingCount;

    /** 卖家被拒绝商品数 */
    private Integer sellerRejectedCount;

    /** 该商品的交易记录数（含进行中与已完成） */
    private Integer productTradeCount;

    /** 该商品的举报总数 */
    private Integer reportCount;

    /** 该商品待处理的举报数，不为 0 时管理员应先核实举报再决定是否放行 */
    private Integer pendingReportCount;

    /** 该商品的举报记录，按提交时间倒序 */
    private List<ReportVO> reports;
}
