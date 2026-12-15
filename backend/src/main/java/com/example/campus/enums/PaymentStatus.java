package com.example.campus.enums;

/**
 * 支付记录状态（闲鱼式担保：钱先进平台担保，确认后放款给卖家）。
 *
 * 本项目不接受现金交易，所有付款都走线上渠道：
 * 买家登记付款 → 模拟支付网关即时确认 → ESCROWED（已进入担保）
 * → 交易完成/超时自动确认 → RELEASED（已放款给卖家）。
 */
public enum PaymentStatus {

    /** 已声明付款（线上渠道会立即推进为担保中，本状态是瞬时中间态） */
    DECLARED,
    /** 已进入平台担保（线上渠道，模拟支付网关确认） */
    ESCROWED,
    /** 已发起退款登记，等待对方确认 */
    REFUND_REQUESTED,
    /** 退款已完成（平台只登记事实，不代为转账） */
    REFUNDED,
    /** 已放款给卖家（交易完成后，模拟放款） */
    RELEASED;

    /** 是否视为"钱已到位"：担保中或已放款 */
    public boolean isFunded() {
        return this == ESCROWED || this == RELEASED;
    }

    public static PaymentStatus of(String value) {
        for (PaymentStatus status : values()) {
            if (status.name().equalsIgnoreCase(value)) {
                return status;
            }
        }
        return null;
    }
}
