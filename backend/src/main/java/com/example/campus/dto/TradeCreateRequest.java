package com.example.campus.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 发起交易（SRS 11.2：买家发起交易时同时提出第一个方案）。
 * 复用 ProposalCreateRequest 作为首个方案，避免两处字段定义漂移。
 */
@Data
public class TradeCreateRequest {

    @NotNull(message = "商品ID不能为空")
    private Long productId;

    @Valid
    @NotNull(message = "交易方案不能为空")
    private ProposalCreateRequest proposal;
}
