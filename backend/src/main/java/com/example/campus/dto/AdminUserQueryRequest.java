package com.example.campus.dto;

import lombok.Data;

/** 管理端用户列表查询条件，由 GET 查询参数绑定 */
@Data
public class AdminUserQueryRequest {

    /** 关键词，同时匹配登录账号与昵称 */
    private String keyword;

    /** USER / ADMIN，不传看全部 */
    private String role;

    /** 1=启用, 0=禁用, 不传看全部 */
    private Integer status;

    private Long current = 1L;

    private Long size = 10L;
}
