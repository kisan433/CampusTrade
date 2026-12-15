package com.example.campus.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 付款方登记一笔支付（定金/订金/尾款/全款）。
 * 平台不代收资金，因此这里登记的是"我已按约定付款"的声明，需收款方确认后才计入已付金额。
 */
@Data
public class TradePaymentCreateRequest {

    /** 见 PaymentType：EARNEST/DEPOSIT/BALANCE/FULL/OTHER */
    @NotBlank(message = "请选择支付类型")
    private String payType;

    /** 见 PaymentChannel */
    @NotBlank(message = "请选择支付渠道")
    private String payChannel;

    @NotNull(message = "请填写支付金额")
    @DecimalMin(value = "0.01", message = "支付金额必须大于0")
    private BigDecimal amount;

    @Size(max = 64, message = "第三方单号不能超过64字")
    private String thirdPartyNo;

    @Size(max = 255, message = "凭证地址不合法")
    private String voucherUrl;

    @Size(max = 255, message = "备注不能超过255字")
    private String remark;
}
