package com.example.campus.enums;

/** 裁决时可附加的处置动作（交易已完成，因此不提供强制关闭交易） */
public enum DisputeExtraAction {

    NONE,
    /** 禁用买家账号 */
    DISABLE_BUYER,
    /** 禁用卖家账号 */
    DISABLE_SELLER;

    public static DisputeExtraAction of(String value) {
        if (value == null || value.isBlank()) {
            return NONE;
        }
        for (DisputeExtraAction action : values()) {
            if (action.name().equalsIgnoreCase(value)) {
                return action;
            }
        }
        return null;
    }
}
