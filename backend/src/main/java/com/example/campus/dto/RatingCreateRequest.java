package com.example.campus.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 交易互评请求（计划书 7.3 的维度）。
 * 评价资格由后端校验：只有 COMPLETED 交易的买卖双方、且本人尚未评价过该交易。
 * descriptionScore 仅买家评卖家时必填（卖家评买家不涉及商品描述）。
 */
@Data
public class RatingCreateRequest {

    @NotNull(message = "请给出总体评分")
    @Min(value = 1, message = "评分最低1星")
    @Max(value = 5, message = "评分最高5星")
    private Integer overallScore;

    @Min(value = 1, message = "评分最低1星")
    @Max(value = 5, message = "评分最高5星")
    private Integer descriptionScore;

    @NotNull(message = "请评价沟通态度")
    @Min(value = 1, message = "评分最低1星")
    @Max(value = 5, message = "评分最高5星")
    private Integer communicationScore;

    @NotNull(message = "请评价守时履约情况")
    @Min(value = 1, message = "评分最低1星")
    @Max(value = 5, message = "评分最高5星")
    private Integer punctualityScore;

    @Size(max = 500, message = "评价内容不能超过500字")
    private String content;
}
