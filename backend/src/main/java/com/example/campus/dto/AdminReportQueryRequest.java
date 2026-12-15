package com.example.campus.dto;

import lombok.Data;

/** 管理端举报列表查询条件，由 GET 查询参数绑定 */
@Data
public class AdminReportQueryRequest {

    /** PENDING / PROCESSING / REJECTED / RESOLVED，见 ReportStatus */
    private String status;

    /** PRODUCT / RATING / TRADE，见 ReportType */
    private String reportType;

    private Long current = 1L;

    private Long size = 10L;
}
