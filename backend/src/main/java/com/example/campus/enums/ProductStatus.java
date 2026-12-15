package com.example.campus.enums;

/**
 * 商品状态（SRS 25 / 计划书 11.1）
 */
public enum ProductStatus {

    /** 草稿 */
    DRAFT,
    /** 待审核 */
    PENDING,
    /** 在售，审核通过 */
    ON_SALE,
    /** 已被有效交易预约 */
    RESERVED,
    /** 已售出 */
    SOLD,
    /** 卖家主动下架 */
    OFF_SHELF,
    /** 审核拒绝 */
    REJECTED
}
