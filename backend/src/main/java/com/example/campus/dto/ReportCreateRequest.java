package com.example.campus.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 提交举报（SRS 20）。
 * 举报类型与目标ID的对应关系由 Service 校验：
 * PRODUCT 必须带 productId，RATING 必须带 ratingId，TRADE 必须带 tradeId。
 */
@Data
public class ReportCreateRequest {

    /** 见 ReportType：PRODUCT / RATING / TRADE / USER */
    @NotBlank(message = "请选择举报类型")
    private String reportType;

    private Long productId;

    private Long tradeId;

    private Long ratingId;

    @NotBlank(message = "举报原因不能为空")
    @Size(max = 200, message = "举报原因不能超过200字")
    private String reason;

    @Size(max = 2000, message = "详细描述不能超过2000字")
    private String description;
}
