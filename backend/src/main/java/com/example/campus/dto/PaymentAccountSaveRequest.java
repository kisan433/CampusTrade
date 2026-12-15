package com.example.campus.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 卖家维护收款方式（支付宝/微信/银行卡/其他） */
@Data
public class PaymentAccountSaveRequest {

    /** 见 PaymentChannel：ALIPAY/WECHAT/BANK/OTHER */
    @NotBlank(message = "请选择收款渠道")
    private String channel;

    @NotBlank(message = "请填写收款账号")
    @Size(max = 100, message = "收款账号不能超过100字")
    private String accountNo;

    @NotBlank(message = "请填写户名，便于买家转账前核对")
    @Size(max = 50, message = "户名不能超过50字")
    private String accountName;

    /** 是否设为默认收款方式 */
    private Boolean isDefault;
}
