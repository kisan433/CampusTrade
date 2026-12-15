import http from '@/utils/request'
import type {
  AiDescriptionRequest,
  ProductDraftSuggestionVO,
  ProductReviewVO,
  AiScheduleRequest,
  PriceReferenceRequest,
  PriceReferenceVO,
  ScheduleSuggestionVO,
  TradeRiskTipsVO,
} from './types'

/**
 * AI 辅助接口（SRS 21）。
 *
 * 后端只返回文本建议，不改任何业务数据；未配置 Key 或上游异常时统一返回 503，
 * 拦截器会弹出提示，页面保持原样即可手动填写，不阻塞发布与协商。
 */

/** 商品描述优化：把建议文案交给卖家确认后自行保存 */
export const optimizeProductDescription = (data: AiDescriptionRequest) =>
  http.post<string>('/ai/product-description', data)

/** 协商摘要：只有该交易的买卖双方可以调用 */
export const summarizeTrade = (tradeId: number) =>
  http.post<string>(`/ai/trades/${tradeId}/summary`)

/**
 * 商品图片识别（多模态）：传入本站上传接口返回的图片地址，
 * 返回标题/分类/成色/描述等待确认的草稿，由卖家核对后填表。
 */
export const recognizeProductImages = (imageUrls: string[]) =>
  http.post<ProductDraftSuggestionVO>('/ai/product-images', { imageUrls })

/**
 * 交易风险提示（SRS 21.5）：规则判定 + AI 话术分析，仅交易双方可调用。
 * AI 不可用时后端仍返回规则提示并把 aiUsed 置为 false。
 */
export const getTradeRiskTips = (tradeId: number) =>
  http.post<TradeRiskTipsVO>(`/ai/trades/${tradeId}/risk-tips`)

/**
 * 管理端商品 AI 预审（仅管理员）：给出需要人工核实的点，
 * 不产出通过/退回结论，最终仍由管理员判断。
 */
export const reviewProductByAi = (productId: number) =>
  http.post<ProductReviewVO>(`/ai/admin/product-review/${productId}`)

/**
 * 时间/地点推荐（SRS 21.3）：给出候选面交方案，用户点「采用」后才填进提方案表单，
 * 最终仍由正常的提方案接口校验并落库。
 */
export const suggestSchedule = (tradeId: number, data: AiScheduleRequest) =>
  http.post<ScheduleSuggestionVO[]>(`/ai/trades/${tradeId}/schedule-suggestions`, data)

/**
 * 价格参考（SRS 21.4）：平台统计口径 + 多平台检索口径。
 * 未配置检索服务时只会返回平台口径，webSearchHint 里会说明。
 */
export const getPriceReference = (data: PriceReferenceRequest) =>
  http.post<PriceReferenceVO>('/ai/price-reference', data)
