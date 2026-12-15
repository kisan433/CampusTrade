package com.example.campus.enums;

/**
 * 举报单流转状态（SRS 20 / 计划书 10.8）。
 *
 * PENDING   ──管理员处理──▶ RESOLVED（举报成立，可附带处置动作）
 *          └──管理员驳回──▶ REJECTED
 * PROCESSING 预留给"已受理未结案"的场景，当前不产生该状态。
 */
public enum ReportStatus {

    /** 待处理 */
    PENDING,
    /** 已受理，处理中 */
    PROCESSING,
    /** 举报不成立，已驳回 */
    REJECTED,
    /** 举报成立，已处置 */
    RESOLVED;

    /** 是否已结案：结案后不允许再次处理 */
    public boolean isClosed() {
        return this == REJECTED || this == RESOLVED;
    }
}
