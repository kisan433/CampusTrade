package com.example.campus.controller;

import com.example.campus.common.Result;
import com.example.campus.dto.AiDescriptionRequest;
import com.example.campus.dto.AiImageRecognizeRequest;
import com.example.campus.dto.AiScheduleRequest;
import com.example.campus.dto.PriceReferenceRequest;
import com.example.campus.security.SecurityUtils;
import com.example.campus.service.AiAssistService;
import com.example.campus.vo.ProductDraftSuggestionVO;
import com.example.campus.vo.ProductReviewVO;
import com.example.campus.vo.ScheduleSuggestionVO;
import com.example.campus.vo.PriceReferenceVO;
import com.example.campus.vo.TradeRiskTipsVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * AI 辅助接口（SRS 21）。全部需要登录，并由 ApiRateLimitFilter 按 IP 限流。
 *
 * 接口只返回文本建议，不修改任何业务数据：
 * 用户确认后仍然调用普通的商品 / 交易接口，由后端重新校验（SRS 21.6）。
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiAssistService aiAssistService;

    /** 商品描述优化：返回建议文案，是否采用由卖家决定 */
    @PostMapping("/product-description")
    public Result<String> optimizeProductDescription(@Valid @RequestBody AiDescriptionRequest request) {
        return Result.success(aiAssistService.optimizeProductDescription(
                SecurityUtils.requireCurrentUserId(), request));
    }

    /** 协商摘要：只有该交易的买卖双方可以调用 */
    @PostMapping("/trades/{tradeId}/summary")
    public Result<String> summarizeTrade(@PathVariable Long tradeId) {
        return Result.success(aiAssistService.summarizeTrade(
                SecurityUtils.requireCurrentUserId(), tradeId));
    }

    /**
     * 商品图片识别（多模态）：卖家先上传图片，AI 给出标题/分类/成色/描述草稿，
     * 卖家确认后仍走正常的发布接口，AI 不直接创建商品。
     */
    @PostMapping("/product-images")
    public Result<ProductDraftSuggestionVO> suggestFromImages(@Valid @RequestBody AiImageRecognizeRequest request) {
        return Result.success(aiAssistService.suggestFromImages(
                SecurityUtils.requireCurrentUserId(), request));
    }

    /**
     * 交易风险提示：规则判定 + AI 话术分析，只有交易双方可调用。
     * AI 不可用时仍返回规则提示（aiUsed=false），不影响本功能可用性。
     */
    @PostMapping("/trades/{tradeId}/risk-tips")
    public Result<TradeRiskTipsVO> riskTips(@PathVariable Long tradeId) {
        return Result.success(aiAssistService.riskTips(
                SecurityUtils.requireCurrentUserId(), tradeId));
    }

    /** 管理端商品预审：仅管理员可用，结论仅供参考，最终仍由管理员决定 */
    @PostMapping("/admin/product-review/{productId}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<ProductReviewVO> reviewProduct(@PathVariable Long productId) {
        return Result.success(aiAssistService.reviewProduct(productId));
    }

    /**
     * 时间 / 地点推荐：只有交易双方可调用。
     * 返回的只是候选方案，用户「采用」后仍走正常的提方案接口（SRS 21.6）。
     */
    @PostMapping("/trades/{tradeId}/schedule-suggestions")
    public Result<java.util.List<ScheduleSuggestionVO>> suggestSchedule(
            @PathVariable Long tradeId,
            @Valid @RequestBody AiScheduleRequest request) {
        return Result.success(aiAssistService.suggestSchedule(
                SecurityUtils.requireCurrentUserId(), tradeId, request));
    }

    /**
     * 价格参考：平台统计口径 + 多平台检索口径。
     * 商品详情页传 productId；发布 / 编辑页传标题、分类、成色。
     */
    @PostMapping("/price-reference")
    public Result<PriceReferenceVO> priceReference(@Valid @RequestBody PriceReferenceRequest request) {
        return Result.success(aiAssistService.priceReference(
                SecurityUtils.requireCurrentUserId(), request));
    }
}
