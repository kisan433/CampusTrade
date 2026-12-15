package com.example.campus.enums;

/**
 * 支付渠道。
 * 本项目不接受现金交易：所有付款都走线上渠道登记，
 * 登记后即视为模拟支付网关确认，款项进入平台担保流程（模拟）。
 *
 * OTHER 保留给支付宝/微信/银行卡之外的线上方式（例如其他第三方支付平台），
 * 但它同样是"线上登记"，不代表线下现金或私下转账。
 */
public enum PaymentChannel {

    ALIPAY("支付宝"),
    WECHAT("微信"),
    BANK("银行卡"),
    OTHER("其他");

    private final String label;

    PaymentChannel(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static PaymentChannel of(String value) {
        for (PaymentChannel channel : values()) {
            if (channel.name().equalsIgnoreCase(value)) {
                return channel;
            }
        }
        return null;
    }
}
