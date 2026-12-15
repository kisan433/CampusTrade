package com.example.campus.dto;

import lombok.Data;

/**
 * 管理端评价列表查询条件（SRS 22 / 33.2 的「评价管理」）。
 * 由 GET 查询参数绑定，不使用 @RequestBody。
 */
@Data
public class AdminRatingQueryRequest {

    /** 1=正常, 0=已判定违规；null 表示全部 */
    private Integer status;

    /** 关键词，匹配评价内容 */
    private String keyword;

    private Long current = 1L;

    private Long size = 10L;
}
