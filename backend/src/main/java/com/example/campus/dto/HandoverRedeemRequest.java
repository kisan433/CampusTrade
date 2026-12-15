package com.example.campus.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 买家当面核销交割码。
 *
 * 注意这里没有"确认已收货"这种布尔声明——核销动作本身就是交割发生的证据，
 * 声明式字段无法区分真假，所以不再提供。
 */
@Data
public class HandoverRedeemRequest {

    /** 卖家当面出示的 6 位数字码 */
    @NotBlank(message = "请向卖家索取交割码")
    private String code;

    /** 核销时上报的纬度（可选，浏览器定位授权后才有） */
    private BigDecimal latitude;

    /** 核销时上报的经度（可选） */
    private BigDecimal longitude;

    /** 交接照片，本站上传接口返回的 /uploads/ 路径，最多 3 张 */
    @Size(max = 3, message = "交接照片最多 3 张")
    private List<String> photoUrls;

    /** 核销备注，例如"已当面验货，屏幕有划痕" */
    @Size(max = 200, message = "核销备注不超过 200 字")
    private String remark;
}
