package com.example.campus.enums;

/**
 * 当面交割验证状态。
 *
 * 与 TradeStatus 解耦：交割记录独立表达"这一次交接"的证据状态，
 * 交易状态机不需要为它增加分支，只在完成判定处读一次交接状态。
 */
public enum HandoverStatus {

    /** 卖家已生成交割码，等待买家当面核销 */
    ISSUED,

    /** 买家已成功核销，交割事件成立（这是交易可完成的硬门槛） */
    REDEEMED,

    /** 卖家主动作废（重新生成时会先把旧记录置为 CANCELLED，历史上保留可追溯） */
    CANCELLED;

    public static HandoverStatus of(String value) {
        for (HandoverStatus status : values()) {
            if (status.name().equalsIgnoreCase(value)) {
                return status;
            }
        }
        return null;
    }
}
