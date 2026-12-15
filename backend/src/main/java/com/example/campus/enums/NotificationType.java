package com.example.campus.enums;

/**
 * 站内通知类型。
 * 目前只有加急提醒会产生站内通知，后续交易状态变化、举报结果、商品审核结果
 * 都可以加到这里，复用同一张 notification 表与同一套未读机制。
 */
public enum NotificationType {

    /** 交易加急提醒：对方催你尽快响应 */
    TRADE_URGENCY,

    /** 交割验证：卖家已出码待买家核销 / 买家已核销待卖家确认 */
    TRADE_HANDOVER
}
