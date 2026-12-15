package com.example.campus.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 交易内的自然语言沟通消息。
 * 与结构化的交易方案分开：消息不改变交易状态（计划书 4.3）。
 */
@Data
public class TradeMessageRequest {

    @NotBlank(message = "消息内容不能为空")
    @Size(max = 1000, message = "消息内容不能超过1000字")
    private String content;
}
