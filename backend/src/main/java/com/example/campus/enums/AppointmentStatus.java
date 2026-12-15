package com.example.campus.enums;

/**
 * 交易预约状态（SRS 16）
 */
public enum AppointmentStatus {

    /** 待确认 */
    PENDING,
    /** 已确认，双方按此预约到场 */
    CONFIRMED,
    /** 已取消 */
    CANCELLED,
    /** 已过期 */
    EXPIRED,
    /** 交易完成 */
    COMPLETED
}
