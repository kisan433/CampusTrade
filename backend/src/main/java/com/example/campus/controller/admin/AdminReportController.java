package com.example.campus.controller.admin;

import com.example.campus.common.PageResult;
import com.example.campus.common.Result;
import com.example.campus.dto.AdminReportQueryRequest;
import com.example.campus.dto.ReportHandleRequest;
import com.example.campus.security.SecurityUtils;
import com.example.campus.service.ReportService;
import com.example.campus.vo.ReportVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员举报处理（SRS 20 / 24），闭环的最后一环：
 * 用户提交举报 → 管理员查看目标摘要 → 给出结论并执行处置动作 → 举报单结案。
 */
@RestController
@RequestMapping("/api/admin/reports")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminReportController {

    private final ReportService reportService;

    @GetMapping
    public Result<PageResult<ReportVO>> list(@ModelAttribute AdminReportQueryRequest query) {
        return Result.success(reportService.pageForAdmin(query));
    }

    @GetMapping("/{id}")
    public Result<ReportVO> detail(@PathVariable Long id) {
        return Result.success(reportService.getDetailForAdmin(id));
    }

    /** 处理结论：upheld=true 成立并可附带处置动作，upheld=false 驳回 */
    @PostMapping("/{id}/handle")
    public Result<Void> handle(@PathVariable Long id,
                               @Valid @RequestBody ReportHandleRequest request) {
        reportService.handle(id, SecurityUtils.requireCurrentUserId(), request);
        return Result.success();
    }
}
