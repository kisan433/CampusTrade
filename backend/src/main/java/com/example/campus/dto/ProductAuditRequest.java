package com.example.campus.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员审核商品（SRS 24：通过 / 退回 + 退回理由 + 修改意见）。
 *
 * 退回时必须同时给出拒绝原因与修改意见，校验放在 Service 层：
 * 只有 approved=false 时才要求这两个字段，注解做不了这种条件校验。
 */
@Data
public class ProductAuditRequest {

    @NotNull(message = "请给出审核结论")
    private Boolean approved;

    @Size(max = 255, message = "退回理由不能超过255字")
    private String rejectReason;

    /** 修改意见：告诉卖家具体怎么改才能重新提交 */
    @Size(max = 500, message = "修改意见不能超过500字")
    private String rejectAdvice;
}
