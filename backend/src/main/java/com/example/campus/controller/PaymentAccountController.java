package com.example.campus.controller;

import com.example.campus.common.Result;
import com.example.campus.dto.PaymentAccountSaveRequest;
import com.example.campus.security.SecurityUtils;
import com.example.campus.service.PaymentAccountService;
import com.example.campus.vo.PaymentAccountVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 卖家收款方式维护（SRS 18 扩展：线上支付的账号中转）。
 * 返回的账号一律脱敏；完整账号只能在具体交易里按需获取并留痕。
 */
@RestController
@RequestMapping("/api/me/payment-accounts")
@RequiredArgsConstructor
public class PaymentAccountController {

    private final PaymentAccountService paymentAccountService;

    @GetMapping
    public Result<List<PaymentAccountVO>> mine() {
        return Result.success(paymentAccountService.listMine(SecurityUtils.requireCurrentUserId()));
    }

    @PostMapping
    public Result<PaymentAccountVO> create(@Valid @RequestBody PaymentAccountSaveRequest request) {
        return Result.success(paymentAccountService.create(
                SecurityUtils.requireCurrentUserId(), request));
    }

    @PutMapping("/{id}")
    public Result<PaymentAccountVO> update(@PathVariable Long id,
                                          @Valid @RequestBody PaymentAccountSaveRequest request) {
        return Result.success(paymentAccountService.update(
                SecurityUtils.requireCurrentUserId(), id, request));
    }

    @PostMapping("/{id}/default")
    public Result<Void> setDefault(@PathVariable Long id) {
        paymentAccountService.setDefault(SecurityUtils.requireCurrentUserId(), id);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        paymentAccountService.delete(SecurityUtils.requireCurrentUserId(), id);
        return Result.success();
    }
}
