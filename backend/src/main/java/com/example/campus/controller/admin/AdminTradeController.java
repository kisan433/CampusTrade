package com.example.campus.controller.admin;

import com.example.campus.common.PageResult;
import com.example.campus.common.Result;
import com.example.campus.dto.AdminTradeQueryRequest;
import com.example.campus.dto.TradeCancelRequest;
import com.example.campus.service.TradeService;
import com.example.campus.vo.AdminTradeVO;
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
 * 管理员交易管理（SRS 24）。
 * 协商内容本身是双方的私密对话，管理端只提供列表与强制关闭，
 * 不开放"以管理员身份进详情页读聊天记录"的能力。
 */
@RestController
@RequestMapping("/api/admin/trades")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminTradeController {

    private final TradeService tradeService;

    @GetMapping
    public Result<PageResult<AdminTradeVO>> list(@ModelAttribute AdminTradeQueryRequest query) {
        return Result.success(tradeService.pageForAdmin(query));
    }

    /** 强制关闭违规交易，请求体可省略，此时使用默认留言文案 */
    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id,
                               @Valid @RequestBody(required = false) TradeCancelRequest request) {
        tradeService.cancelByAdmin(id, request == null ? null : request.getReason());
        return Result.success();
    }
}
