import http, { type PageResult } from '@/utils/request'
import type {
  ProposalCreateRequest,
  TradeCreateRequest,
  TradeDetailVO,
  TradeListVO,
  TradeRole,
  TradeStatus,
  TradeUrgencyVO,
} from './types'

export interface TradeQuery {
  /** BUYER 只看我买到的，SELLER 只看我卖出的，不传看全部 */
  role?: TradeRole | ''
  status?: TradeStatus | ''
  current?: number
  size?: number
}

/** 发起交易，同时提交第一个方案 */
export const createTrade = (data: TradeCreateRequest) =>
  http.post<number>('/trades', data)

/** 我参与的交易 */
export const getMyTrades = (params: TradeQuery) =>
  http.get<PageResult<TradeListVO>>('/trades', { params })

/** 交易详情，含完整协商历史、消息、预约与评价 */
export const getTradeDetail = (id: number) =>
  http.get<TradeDetailVO>(`/trades/${id}`)

/** 提出新一轮方案 */
export const createProposal = (tradeId: number, data: ProposalCreateRequest) =>
  http.post<number>(`/trades/${tradeId}/proposals`, data)

/** 接受对方方案，生成预约 */
export const acceptProposal = (tradeId: number, proposalId: number) =>
  http.post<void>(`/trades/${tradeId}/proposals/${proposalId}/accept`)

/** 拒绝方案。卖家拒绝首个意向会直接关闭整笔交易 */
export const rejectProposal = (tradeId: number, proposalId: number) =>
  http.post<void>(`/trades/${tradeId}/proposals/${proposalId}/reject`)

/** 发送沟通消息，不改变交易状态 */
export const sendMessage = (tradeId: number, content: string) =>
  http.post<number>(`/trades/${tradeId}/messages`, { content })

export const cancelTrade = (tradeId: number) =>
  http.post<void>(`/trades/${tradeId}/cancel`)

/**
 * 加急提醒对方。平台是短轮询而非 WebSocket，等待响应时用这条主动提醒通道，
 * 后端会按对方手机号模拟发短信（未绑定则降级为站内提醒），同一方 30 分钟内只能成功一次。
 */
export const urgeTrade = (tradeId: number) =>
  http.post<TradeUrgencyVO>(`/trades/${tradeId}/urgency`)

/** 买家确认收到。单方确认不会让交易完成 */
export const confirmByBuyer = (tradeId: number) =>
  http.post<void>(`/trades/${tradeId}/confirm/buyer`)

/** 卖家确认交付。单方确认不会让交易完成 */
export const confirmBySeller = (tradeId: number) =>
  http.post<void>(`/trades/${tradeId}/confirm/seller`)

// ---------------- 退货协商（校内面交，不走物流寄回） ----------------

/** 提出一轮退货方案：退款金额（可部分退款）+ 当面退还时间地点 */
export const createReturnProposal = (tradeId: number, data: ProposalCreateRequest) =>
  http.post<number>(`/trades/${tradeId}/return/proposals`, data)

/** 接受对方退货方案，生成当面退还的约定 */
export const acceptReturnProposal = (tradeId: number, proposalId: number) =>
  http.post<void>(`/trades/${tradeId}/return/proposals/${proposalId}/accept`)

export const rejectReturnProposal = (tradeId: number, proposalId: number) =>
  http.post<void>(`/trades/${tradeId}/return/proposals/${proposalId}/reject`)

/** 当面退还双确认 */
export const confirmReturnByBuyer = (tradeId: number) =>
  http.post<void>(`/trades/${tradeId}/return/confirm/buyer`)

export const confirmReturnBySeller = (tradeId: number) =>
  http.post<void>(`/trades/${tradeId}/return/confirm/seller`)
