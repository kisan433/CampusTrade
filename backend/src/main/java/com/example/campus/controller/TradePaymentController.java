package com.example.campus.controller;

import com.example.campus.common.Result;
import com.example.campus.dto.TradePaymentCreateRequest;
import com.example.campus.security.SecurityUtils;
import com.example.campus.service.PaymentAccountService;
import com.example.campus.service.TradePaymentService;
import com.example.campus.vo.PaymentAccountRevealVO;
import com.example.campus.vo.PaymentAccountVO;
import com.example.campus.vo.TradePaymentVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 交易内的支付环节（模拟担保：平台记录并确认资金往来，不实际代收）。
 * 支付汇总随交易详情返回，这里只提供会改变状态的动作与敏感信息获取。
 */
@RestController
@RequestMapping("/api/trades/{tradeId}")
@RequiredArgsConstructor
public class TradePaymentController {

    private final TradePaymentService tradePaymentService;
    private final PaymentAccountService paymentAccountService;

    /**
     * 买家登记一笔支付。
     * 走平台担保（方案 A）后，买家不再需要向卖家直接转账，
     * 因此这里不再提供卖家收款账号的查看接口——账号只作为平台放款目标。
     */
    @PostMapping("/payments")
    public Result<TradePaymentVO> declare(@PathVariable Long tradeId,
                                          @Valid @RequestBody TradePaymentCreateRequest request) {
        return Result.success(tradePaymentService.declare(
                SecurityUtils.requireCurrentUserId(), tradeId, request));
    }

    /** 买家发起退款申请（第一步），卖家随后同意或拒绝 */
    @PostMapping("/payments/{paymentId}/refund")
    public Result<Void> requestRefund(@PathVariable Long tradeId, @PathVariable Long paymentId,
                                      @RequestParam(required = false) String reason) {
        tradePaymentService.requestRefund(
                SecurityUtils.requireCurrentUserId(), tradeId, paymentId, reason);
        return Result.success();
    }

    /** 卖家同意退款 */
    @PostMapping("/payments/{paymentId}/refund/confirm")
    public Result<Void> confirmRefund(@PathVariable Long tradeId, @PathVariable Long paymentId) {
        tradePaymentService.confirmRefund(SecurityUtils.requireCurrentUserId(), tradeId, paymentId);
        return Result.success();
    }

    /** 卖家拒绝退款申请（可附理由，拒绝后退回原状态） */
    @PostMapping("/payments/{paymentId}/refund/reject")
    public Result<Void> rejectRefund(@PathVariable Long tradeId, @PathVariable Long paymentId,
                                     @RequestParam(required = false) String reason) {
        tradePaymentService.rejectRefund(
                SecurityUtils.requireCurrentUserId(), tradeId, paymentId, reason);
        return Result.success();
    }
}
