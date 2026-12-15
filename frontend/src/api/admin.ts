import http, { type PageResult } from '@/utils/request'
import type {
  AdminDisputeDetailVO,
  AdminReportQuery,
  AdminReportVO,
  AdminRatingQuery,
  AdminRatingVO,
  AdminStatsVO,
  AdminTradeQuery,
  AdminTradeVO,
  AdminUserQuery,
  AdminUserVO,
  CampusTradeLocation,
  Category,
  CategorySaveRequest,
  LocationSaveRequest,
  ReportHandleRequest,
  RefundResolutionRequest,
  DisputeResolutionVO,
} from './types'

/**
 * 管理后台首页统计：计数卡片与 ECharts 图表数据（分类占比、近 14 天每日交易量、
 * 交易成功率）一次返回，全部由数据库实时聚合。
 */
export const getAdminStats = () =>
  http.get<AdminStatsVO>('/admin/stats')

// ---------------- 用户管理（SRS 24） ----------------

export const getAdminUsers = (params: AdminUserQuery) =>
  http.get<PageResult<AdminUserVO>>('/admin/users', { params })

/** 禁用违规账号或恢复误禁账号，后端会拦下"管理员禁用自己" */
export const updateAdminUserStatus = (id: number, status: number) =>
  http.post<void>(`/admin/users/${id}/status`, { status })

// ---------------- 分类管理（SRS 26） ----------------

/** 含已停用分类，便于重新启用 */
export const getAdminCategories = () => http.get<Category[]>('/admin/categories')

export const createAdminCategory = (data: CategorySaveRequest) =>
  http.post<number>('/admin/categories', data)

export const updateAdminCategory = (id: number, data: CategorySaveRequest) =>
  http.put<void>(`/admin/categories/${id}`, data)

export const updateAdminCategoryStatus = (id: number, status: number) =>
  http.post<void>(`/admin/categories/${id}/status`, { status })

/** 仅当分类下没有商品时可删除，否则后端会提示改用停用 */
export const deleteAdminCategory = (id: number) =>
  http.delete<void>(`/admin/categories/${id}`)

// ---------------- 校园交易点管理（SRS 15） ----------------

export const getAdminLocations = (params?: { campus?: string; area?: string }) =>
  http.get<CampusTradeLocation[]>('/admin/locations', { params })

export const createAdminLocation = (data: LocationSaveRequest) =>
  http.post<number>('/admin/locations', data)

export const updateAdminLocation = (id: number, data: LocationSaveRequest) =>
  http.put<void>(`/admin/locations/${id}`, data)

export const updateAdminLocationStatus = (id: number, status: number) =>
  http.post<void>(`/admin/locations/${id}/status`, { status })

/** 仅当交易点从未被商品、方案或预约引用时可删除 */
export const deleteAdminLocation = (id: number) =>
  http.delete<void>(`/admin/locations/${id}`)

// ---------------- 交易管理（SRS 24） ----------------

export const getAdminTrades = (params: AdminTradeQuery) =>
  http.get<PageResult<AdminTradeVO>>('/admin/trades', { params })

/** 强制关闭违规交易，请求体可省略；关闭会释放商品并作废预约 */
export const cancelAdminTrade = (id: number, reason?: string) =>
  http.post<void>(`/admin/trades/${id}/cancel`, { reason })

// ---------------- 超时争议处理（退货协商超时转管理员） ----------------

/** 争议详情：退货方案、支付记录、留言时间线、历史裁决 */
export const getAdminDispute = (tradeId: number) =>
  http.get<AdminDisputeDetailVO>(`/admin/trades/${tradeId}/dispute`)

/** 裁决：退款成立 / 不成立 / 退回继续协商，并写留痕 */
export const resolveAdminDispute = (tradeId: number, data: RefundResolutionRequest) =>
  http.post<DisputeResolutionVO>(`/admin/trades/${tradeId}/dispute/refund-resolution`, data)

// ---------------- 举报处理（SRS 20 / 24） ----------------

export const getAdminReports = (params: AdminReportQuery) =>
  http.get<PageResult<AdminReportVO>>('/admin/reports', { params })

export const getAdminReportDetail = (id: number) =>
  http.get<AdminReportVO>(`/admin/reports/${id}`)

// ---------------- 评价管理 ----------------

/** 管理端评价列表，可按状态与评价内容筛选 */
export const getAdminRatings = (params: AdminRatingQuery) =>
  http.get<PageResult<AdminRatingVO>>('/admin/ratings', { params })

/** status=0 标记违规（不计入卖家信用），status=1 恢复 */
export const updateAdminRatingStatus = (id: number, status: number) =>
  http.post<void>(`/admin/ratings/${id}/status`, { status })

export const handleAdminReport = (id: number, data: ReportHandleRequest) =>
  http.post<void>(`/admin/reports/${id}/handle`, data)
