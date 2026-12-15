package com.example.campus.service;

import com.example.campus.dto.AiDescriptionRequest;
import com.example.campus.dto.AiImageRecognizeRequest;
import com.example.campus.dto.AiScheduleRequest;
import com.example.campus.dto.PriceReferenceRequest;
import com.example.campus.vo.ProductDraftSuggestionVO;
import com.example.campus.vo.ProductReviewVO;
import com.example.campus.vo.PriceReferenceVO;
import com.example.campus.vo.ScheduleSuggestionVO;
import com.example.campus.vo.TradeRiskTipsVO;

import java.util.List;

/**
 * AI 辅助能力（SRS 21 / 计划书阶段 13）。
 *
 * 边界：AI 只产出文本建议，不触碰任何业务状态；
 * 用户确认后仍然走正常业务接口，由后端重新校验后落库（SRS 21.6）。
 */
public interface AiAssistService {

    /** 商品描述优化：返回建议文案，前端填进输入框由卖家自行决定是否采用 */
    String optimizeProductDescription(Long userId, AiDescriptionRequest request);

    /** 协商摘要：仅交易双方可调用，数据来源是该交易自己的方案与留言 */
    String summarizeTrade(Long userId, Long tradeId);

    /**
     * 商品图片识别（多模态）：根据卖家上传的照片给出标题、分类、成色、描述等草稿，
     * 仅供卖家确认后填表，不直接创建或修改商品。
     */
    ProductDraftSuggestionVO suggestFromImages(Long userId, AiImageRecognizeRequest request);

    /**
     * 交易风险提示（SRS 21.5）：规则判定 + AI 话术分析。
     * AI 不可用时只返回规则提示，不影响本功能可用性。
     */
    TradeRiskTipsVO riskTips(Long userId, Long tradeId);

    /**
     * 管理端商品预审：只对文案与图片做合规与完整度分析，给出核实建议，
     * 不产出"通过/退回"的结论。
     */
    ProductReviewVO reviewProduct(Long productId);

    /**
     * 时间 / 地点推荐（SRS 21.3）：结合我的可用时间、对方历史方案与平台校园交易点，
     * 给出若干候选方案。用户确认后仍走正常的提方案接口。
     */
    List<ScheduleSuggestionVO> suggestSchedule(Long userId, Long tradeId, AiScheduleRequest request);

    /**
     * 价格参考（SRS 21.4）：平台统计口径 + 多平台检索口径，
     * 只给参考区间与解释，不参与定价（SRS 明确"不代表平台定价"）。
     */
    PriceReferenceVO priceReference(Long userId, PriceReferenceRequest request);
}
