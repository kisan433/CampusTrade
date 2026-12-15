package com.example.campus.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * AI 时间 / 地点推荐的输入（SRS 21.3 / 计划书 8.4）。
 *
 * 当前用户只能提供自己的可用时间与偏好，对方的偏好从该交易的方案历史里取，
 * 可选地点固定限定在平台启用中的校园交易点内。
 */
@Data
public class AiScheduleRequest {

    /** 例如「周三 18:00 之后、周末全天」 */
    @NotBlank(message = "请填写你的可用时间")
    @Size(max = 200, message = "可用时间描述过长")
    private String availableTimes;

    /** 例如「图书馆附近」「不想跑太远」，可为空 */
    @Size(max = 100, message = "偏好地点描述过长")
    private String preferredLocation;
}
