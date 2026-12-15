package com.example.campus.controller.admin;

import com.example.campus.common.PageResult;
import com.example.campus.common.Result;
import com.example.campus.service.TradeFeeService;
import com.example.campus.vo.TradeFeeVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台服务费台账（管理端）。
 * 平台不接触资金，因此这里只维护"应付 / 已结算 / 已免收"状态。
 */
@RestController
@RequestMapping("/api/admin/fees")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminFeeController {

    private final TradeFeeService tradeFeeService;

    @GetMapping
    public Result<PageResult<TradeFeeVO>> list(@RequestParam(required = false) String status,
                                               @RequestParam(defaultValue = "1") long current,
                                               @RequestParam(defaultValue = "10") long size) {
        return Result.success(tradeFeeService.pageForAdmin(status, current, size));
    }

    /** 标记已结算（线下按台账向卖家收取） */
    @PostMapping("/{id}/settle")
    public Result<Void> settle(@PathVariable Long id) {
        tradeFeeService.settle(id);
        return Result.success();
    }
}
