package com.example.campus.controller;

import com.example.campus.common.PageResult;
import com.example.campus.common.Result;
import com.example.campus.dto.ProposalCreateRequest;
import com.example.campus.dto.TradeCreateRequest;
import com.example.campus.dto.TradeMessageRequest;
import com.example.campus.security.SecurityUtils;
import com.example.campus.service.TradeService;
import com.example.campus.vo.TradeDetailVO;
import com.example.campus.vo.TradeListVO;
import com.example.campus.vo.TradeUrgencyVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 交易协商（SRS 11~17 / 计划书 4~6）。
 *
 * 所有接口都以服务端解析出的当前用户为准，不接受请求里传入的身份参数。
 * 状态推进全部由 TradeService 依据状态机决定，前端无法直接指定目标状态。
 */
@RestController
@RequestMapping("/api/trades")
@RequiredArgsConstructor
public class TradeController {

    private final TradeService tradeService;

    /** 发起交易，同时提交第一个方案 */
    @PostMapping
    public Result<Long> create(@Valid @RequestBody TradeCreateRequest request) {
        return Result.success(tradeService.createTrade(SecurityUtils.requireCurrentUserId(), request));
    }

    /**
     * 我参与的交易。role 传 BUYER / SELLER 只看一侧，不传看全部。
     * status 只是筛选自己交易的展示条件，不涉及越权：用户ID由服务端强制。
     */
    @GetMapping
    public Result<PageResult<TradeListVO>> myTrades(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size) {
        return Result.success(tradeService.pageMyTrades(
                SecurityUtils.requireCurrentUserId(), role, status, current, size));
    }

    /** 交易详情，含完整协商历史、消息、预约与评价。只有买卖双方可访问 */
    @GetMapping("/{id}")
    public Result<TradeDetailVO> detail(@PathVariable Long id) {
        return Result.success(tradeService.getDetail(SecurityUtils.requireCurrentUserId(), id));
    }

    /** 提出新一轮方案 */
    @PostMapping("/{id}/proposals")
    public Result<Long> propose(@PathVariable Long id,
                               @Valid @RequestBody ProposalCreateRequest request) {
        return Result.success(
                tradeService.createProposal(SecurityUtils.requireCurrentUserId(), id, request));
    }

    /** 接受对方方案，生成预约 */
    @PostMapping("/{id}/proposals/{proposalId}/accept")
    public Result<Void> accept(@PathVariable Long id, @PathVariable Long proposalId) {
        tradeService.acceptProposal(SecurityUtils.requireCurrentUserId(), id, proposalId);
        return Result.success();
    }

    /** 拒绝方案 */
    @PostMapping("/{id}/proposals/{proposalId}/reject")
    public Result<Void> reject(@PathVariable Long id, @PathVariable Long proposalId) {
        tradeService.rejectProposal(SecurityUtils.requireCurrentUserId(), id, proposalId);
        return Result.success();
    }

    /** 发送沟通消息 */
    @PostMapping("/{id}/messages")
    public Result<Long> message(@PathVariable Long id,
                               @Valid @RequestBody TradeMessageRequest request) {
        return Result.success(
                tradeService.sendMessage(SecurityUtils.requireCurrentUserId(), id, request));
    }

    /**
     * 加急提醒对方（模拟发送短信，对方未绑定手机号则改为站内提醒）。
     * 平台用短轮询而非 WebSocket，等待响应的一方需要这条主动提醒通道。
     */
    @PostMapping("/{id}/urgency")
    public Result<TradeUrgencyVO> urge(@PathVariable Long id) {
        return Result.success(
                tradeService.urgeTrade(SecurityUtils.requireCurrentUserId(), id));
    }

    /** 取消交易 */
    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        tradeService.cancelTrade(SecurityUtils.requireCurrentUserId(), id);
        return Result.success();
    }

    /** 买家确认收到。单方确认不会让交易完成 */
    @PostMapping("/{id}/confirm/buyer")
    public Result<Void> confirmBuyer(@PathVariable Long id) {
        tradeService.confirmByBuyer(SecurityUtils.requireCurrentUserId(), id);
        return Result.success();
    }

    /** 卖家确认交付。单方确认不会让交易完成 */
    @PostMapping("/{id}/confirm/seller")
    public Result<Void> confirmSeller(@PathVariable Long id) {
        tradeService.confirmBySeller(SecurityUtils.requireCurrentUserId(), id);
        return Result.success();
    }
}
