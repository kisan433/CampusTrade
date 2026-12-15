package com.example.campus.enums;

/** 平台服务费台账状态 */
public enum FeeStatus {

    /** 待结算 */
    PENDING,
    /** 已结算 */
    SETTLED,
    /** 已免收（预留给后续可能的减免策略，本项目当前不产生该状态） */
    WAIVED;

    public static FeeStatus of(String value) {
        for (FeeStatus status : values()) {
            if (status.name().equalsIgnoreCase(value)) {
                return status;
            }
        }
        return null;
    }
}
