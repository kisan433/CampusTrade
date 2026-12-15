package com.example.campus.controller.admin;

import com.example.campus.common.Result;
import com.example.campus.dto.RefundResolutionRequest;
import com.example.campus.security.SecurityUtils;
import com.example.campus.service.AdminDisputeService;
import com.example.campus.vo.AdminDisputeDetailVO;
import com.example.campus.vo.DisputeResolutionVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端超时争议处理（退货协商超时转管理员）。
 * 先看证据包再裁决：退款成立 / 不成立 / 退回继续协商，全部留痕。
 */
@RestController
@RequestMapping("/api/admin/trades/{tradeId}/dispute")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminDisputeController {

    private final AdminDisputeService adminDisputeService;

    /** 争议详情（证据包） */
    @GetMapping
    public Result<AdminDisputeDetailVO> detail(@PathVariable Long tradeId) {
        return Result.success(adminDisputeService.detail(tradeId));
    }

    /** 裁决并留痕 */
    @PostMapping("/refund-resolution")
    public Result<DisputeResolutionVO> resolve(@PathVariable Long tradeId,
                                               @Valid @RequestBody RefundResolutionRequest request) {
        return Result.success(adminDisputeService.resolve(
                tradeId, SecurityUtils.requireCurrentUserId(), request));
    }
}
