import http from '@/utils/request'
import type { ReportCreateRequest } from './types'

/**
 * 提交举报。举报类型必须与目标ID匹配：
 * PRODUCT 带 productId，RATING 带 ratingId，TRADE 带 tradeId。
 * 管理员的查看与处理见 api/admin.ts。
 */
export const createReport = (data: ReportCreateRequest) =>
  http.post<number>('/reports', data)
