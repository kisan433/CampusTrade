package com.example.campus.enums;

/**
 * 交易方案状态（计划书 4.4）
 *
 * 历史方案必须完整保留，接受某个方案时其余 PROPOSED 方案转为 SUPERSEDED，
 * 而不是被删除或覆盖（SRS 12）。
 */
public enum ProposalStatus {

    /** 已提出，等待对方响应 */
    PROPOSED,
    /** 已被对方接受，成为最终方案 */
    ACCEPTED,
    /** 已被对方拒绝 */
    REJECTED,
    /** 已被更新的方案替代 */
    SUPERSEDED,
    /** 交易取消导致失效 */
    CANCELLED
}
