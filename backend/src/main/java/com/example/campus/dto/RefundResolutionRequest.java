package com.example.campus.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/** 管理员处理退货争议（超时转管理员后） */
@Data
public class RefundResolutionRequest {

    /** 见 DisputeConclusion */
    @NotBlank(message = "请选择裁决结论")
    private String conclusion;

    /** 判定退款成立时可指定裁定金额（支持部分退款）；为空则用协商金额 */
    private BigDecimal refundAmount;

    @NotBlank(message = "请填写裁决理由")
    @Size(max = 500, message = "理由不能超过500字")
    private String reason;

    /** 见 DisputeExtraAction，可省略 */
    private String extraAction;
}
