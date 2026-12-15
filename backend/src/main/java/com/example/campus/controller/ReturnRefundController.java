package com.example.campus.controller;

import com.example.campus.common.Result;
import com.example.campus.dto.ProposalCreateRequest;
import com.example.campus.security.SecurityUtils;
import com.example.campus.service.ReturnRefundService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 退货协商（校内面交场景：不走物流寄回，退货与购买同构）。
 * 流程：提出退货方案（可部分退款）→ 对方接受/拒绝 → 到点当面退还 → 双方确认 → 退款登记生效。
 * 超期未确认由 ReturnRefundService 置为 NEEDS_MANUAL 交管理员，不自动退款。
 */
@RestController
@RequestMapping("/api/trades/{tradeId}/return")
@RequiredArgsConstructor
public class ReturnRefundController {

    private final ReturnRefundService returnRefundService;

    /** 提出一轮退货方案：退款金额 + 当面退还时间地点 */
    @PostMapping("/proposals")
    public Result<Long> propose(@PathVariable Long tradeId,
                                @Valid @RequestBody ProposalCreateRequest request) {
        return Result.success(returnRefundService.createProposal(
                SecurityUtils.requireCurrentUserId(), tradeId, request));
    }

    @PostMapping("/proposals/{proposalId}/accept")
    public Result<Void> accept(@PathVariable Long tradeId, @PathVariable Long proposalId) {
        returnRefundService.acceptProposal(SecurityUtils.requireCurrentUserId(), tradeId, proposalId);
        return Result.success();
    }

    @PostMapping("/proposals/{proposalId}/reject")
    public Result<Void> reject(@PathVariable Long tradeId, @PathVariable Long proposalId) {
        returnRefundService.rejectProposal(SecurityUtils.requireCurrentUserId(), tradeId, proposalId);
        return Result.success();
    }

    /** 买家确认已退还 */
    @PostMapping("/confirm/buyer")
    public Result<Void> confirmBuyer(@PathVariable Long tradeId) {
        returnRefundService.confirmByBuyer(SecurityUtils.requireCurrentUserId(), tradeId);
        return Result.success();
    }

    /** 卖家确认已收回 */
    @PostMapping("/confirm/seller")
    public Result<Void> confirmSeller(@PathVariable Long tradeId) {
        returnRefundService.confirmBySeller(SecurityUtils.requireCurrentUserId(), tradeId);
        return Result.success();
    }
}
