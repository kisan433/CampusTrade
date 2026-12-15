package com.example.campus.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员强制关闭交易的说明。
 * 请求体允许省略，此时使用默认文案，因此不做 @NotNull 校验。
 */
@Data
public class TradeCancelRequest {

    @Size(max = 200, message = "关闭原因不能超过200字")
    private String reason;
}
