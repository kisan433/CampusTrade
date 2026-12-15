package com.example.campus.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * AI 商品描述优化的输入（SRS 21.1 / 计划书 8.2）。
 * 只收集商品本身的字段，不含卖家身份信息——发给外部 AI 的数据遵循最小化原则（8.7）。
 */
@Data
public class AiDescriptionRequest {

    @NotBlank(message = "请先填写商品名称")
    @Size(max = 100, message = "商品名称不能超过100字")
    private String title;

    @Size(max = 50, message = "分类名称不能超过50字")
    private String categoryName;

    @Size(max = 20, message = "成色不能超过20字")
    private String condition;

    @Size(max = 50, message = "使用时长不能超过50字")
    private String usageDuration;

    /** 卖家当前填写的描述，可能很短甚至为空 */
    @Size(max = 5000, message = "商品描述过长")
    private String description;

    @Size(max = 5000, message = "瑕疵说明过长")
    private String defectDescription;

    @Size(max = 255, message = "配件说明过长")
    private String accessoryDescription;
}
