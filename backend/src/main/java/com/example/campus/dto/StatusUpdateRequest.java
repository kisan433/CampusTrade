package com.example.campus.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 管理端启用/禁用开关，用户、分类、校园交易点共用 */
@Data
public class StatusUpdateRequest {

    @NotNull(message = "请指定状态")
    private Integer status;
}
