package com.example.campus.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 管理端校园交易点新增/修改 */
@Data
public class LocationSaveRequest {

    @NotBlank(message = "请填写校区")
    private String campus;

    private String area;

    @NotBlank(message = "请填写交易点名称")
    private String name;

    private String description;

    private Integer sort;
}
