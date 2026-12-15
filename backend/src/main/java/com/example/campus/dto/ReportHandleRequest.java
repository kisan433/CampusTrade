package com.example.campus.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 管理端举报处理决定。
 * upheld=false 时 action 必须为 NONE（驳回举报）；
 * upheld=true 时按举报类型执行处置动作（也允许 NONE 仅记录成立）。
 */
@Data
public class ReportHandleRequest {

    @NotNull(message = "请给出处理结论")
    private Boolean upheld;

    /** NONE / OFF_SHELF_PRODUCT / DISABLE_USER / CANCEL_TRADE / MARK_RATING_VIOLATION */
    private String action;

    private String handleResult;
}
