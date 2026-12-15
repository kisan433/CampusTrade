package com.example.campus.controller;

import com.example.campus.common.Result;
import com.example.campus.dto.HandoverRedeemRequest;
import com.example.campus.security.SecurityUtils;
import com.example.campus.service.HandoverService;
import com.example.campus.vo.HandoverCodeVO;
import com.example.campus.vo.HandoverVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 当面交割验证（把"确认声明"升级为"双方共同参与、只可能发生在现场的事件"）。
 *
 * 接口设计上有意只提供"出码 / 核销 / 查看"三个动作，
 * **不提供任何查询交割码明文的接口**——库中只有哈希，码只在出码响应里出现一次。
 */
@RestController
@RequestMapping("/api/trades/{tradeId}/handover")
@RequiredArgsConstructor
public class HandoverController {

    private final HandoverService handoverService;

    /**
     * 卖家生成（或重新生成）交割码，当面出示给买家核销。
     * 重新生成会让旧码立即失效，用于发现码外泄时轮换。
     */
    @PostMapping("/code")
    public Result<HandoverCodeVO> issueCode(@PathVariable Long tradeId) {
        return Result.success(handoverService.issueCode(SecurityUtils.requireCurrentUserId(), tradeId));
    }

    /** 买家当面核销交割码；核销成功即产生一条交割已验证的事实 */
    @PostMapping("/redeem")
    public Result<HandoverVO> redeem(@PathVariable Long tradeId,
                                     @Valid @RequestBody HandoverRedeemRequest request) {
        return Result.success(handoverService.redeem(
                SecurityUtils.requireCurrentUserId(), tradeId, request));
    }

    /** 查看本交易的交割状态，只有交易双方可访问 */
    @GetMapping
    public Result<HandoverVO> detail(@PathVariable Long tradeId) {
        return Result.success(handoverService.detail(SecurityUtils.requireCurrentUserId(), tradeId));
    }
}
