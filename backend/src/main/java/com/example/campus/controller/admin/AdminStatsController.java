package com.example.campus.controller.admin;

import com.example.campus.common.Result;
import com.example.campus.service.AdminStatsService;
import com.example.campus.vo.AdminStatsVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理后台首页统计（SRS 22.1 / 计划书阶段 12）：
 * 计数卡片与 ECharts 图表数据一次返回，前端只需要一个请求。
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminStatsController {

    private final AdminStatsService adminStatsService;

    @GetMapping("/stats")
    public Result<AdminStatsVO> stats() {
        return Result.success(adminStatsService.getStats());
    }
}
