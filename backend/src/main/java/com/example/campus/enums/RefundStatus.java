package com.example.campus.enums;

/**
 * 退货协商状态，与购买协商同构：多轮方案 → 接受 → 当面退还双确认。
 * 约定时间过后未完成双确认时进入 NEEDS_MANUAL 交管理员处理，
 * 按约定不自动放款、也不自动扣款。
 */
public enum RefundStatus {

    /** 退货协商中（多轮方案往来） */
    NEGOTIATING,
    /** 已达成退货约定，等待到点当面退还 */
    AGREED,
    /** 已到约定时间，等待双方当面确认 */
    MEETING,
    /** 双方确认完成，退款登记生效 */
    COMPLETED,
    /** 超时未确认，转管理员处理 */
    NEEDS_MANUAL,
    /** 管理员判定退款不成立，退货协商终止 */
    REJECTED;

    public boolean isNegotiable() {
        return this == NEGOTIATING;
    }

    public static RefundStatus of(String value) {
        for (RefundStatus status : values()) {
            if (status.name().equalsIgnoreCase(value)) {
                return status;
            }
        }
        return null;
    }
}
