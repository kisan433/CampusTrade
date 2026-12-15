package com.example.campus.controller;

import com.example.campus.common.Result;
import com.example.campus.dto.ReportCreateRequest;
import com.example.campus.security.SecurityUtils;
import com.example.campus.service.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 举报提交（SRS 20）。管理员的查看与处理见 AdminReportController。
 */
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @PostMapping
    public Result<Long> create(@Valid @RequestBody ReportCreateRequest request) {
        return Result.success(reportService.createReport(SecurityUtils.requireCurrentUserId(), request));
    }
}
