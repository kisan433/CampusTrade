package com.example.campus.enums;

/** 付款时机，作为方案的一部分协商，避免事后扯皮"先给钱还是先验货" */
public enum PayTiming {

    /** 先付款再交付 */
    PREPAY("先付款"),
    /** 当面钱货两清 */
    ON_SITE("当面付"),
    /** 验货无误后付款 */
    AFTER_INSPECT("验货后付");

    private final String label;

    PayTiming(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static PayTiming of(String value) {
        for (PayTiming timing : values()) {
            if (timing.name().equalsIgnoreCase(value)) {
                return timing;
            }
        }
        return null;
    }
}
