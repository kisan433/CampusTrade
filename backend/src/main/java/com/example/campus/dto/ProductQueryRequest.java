package com.example.campus.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 商品列表查询条件。由 GET 查询参数绑定，不使用 @RequestBody。
 *
 * sortBy 只是候选意图，实际排序字段必须在 Service 层走白名单映射，
 * 绝不能把前端字符串拼进 SQL（SRS 27.2 / 计划书 17.1）。
 */
@Data
public class ProductQueryRequest {

    /** 关键词，匹配商品名称 */
    private String keyword;

    private Long categoryId;

    private BigDecimal minPrice;

    private BigDecimal maxPrice;

    /** 成色 */
    private String condition;

    /** 商品状态，游客列表固定为 ON_SALE，管理端可指定 PENDING 等 */
    private String status;

    /** 卖家用户 ID，用于卖家主页展示其在售商品 */
    private Long sellerId;

    /** 排序字段：created_at / price / view_count */
    private String sortBy;

    /** 排序方向：asc / desc */
    private String sortOrder;

    private Long current = 1L;

    private Long size = 12L;
}
