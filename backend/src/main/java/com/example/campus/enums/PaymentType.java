package com.example.campus.enums;

/**
 * 支付类型。
 * 定金与订金在平台文案里必须区分：定金有担保性质、适用定金罚则（民法典 §586-587，
 * 且不得超过标的额 20%）；订金一般视为预付款，不适用罚则。平台仅记录，不代收不垫付。
 */
public enum PaymentType {

    /** 定金：有担保性质，适用定金罚则 */
    EARNEST("定金"),
    /** 订金：预付款性质，无担保效力 */
    DEPOSIT("订金"),
    /** 尾款 */
    BALANCE("尾款"),
    /** 全款 */
    FULL("全款"),
    /** 其他阶段款项 */
    OTHER("其他");

    private final String label;

    PaymentType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static PaymentType of(String value) {
        for (PaymentType type : values()) {
            if (type.name().equalsIgnoreCase(value)) {
                return type;
            }
        }
        return null;
    }
}
