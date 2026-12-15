package com.example.campus.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 管理端分类新增/修改 */
@Data
public class CategorySaveRequest {

    @NotBlank(message = "请填写分类名称")
    private String name;

    private Integer sort;
}
