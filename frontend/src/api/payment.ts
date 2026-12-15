import http from '@/utils/request'
import type {
  PaymentAccountRevealVO,
  PaymentAccountSaveRequest,
  PaymentAccountVO,
  TradePaymentCreateRequest,
  TradePaymentVO,
} from './types'

// ---------------- 卖家收款方式（个人中心维护） ----------------

/** 我的收款方式，账号一律脱敏返回 */
export const getMyPaymentAccounts = () =>
  http.get<PaymentAccountVO[]>('/me/payment-accounts')

export const createPaymentAccount = (data: PaymentAccountSaveRequest) =>
  http.post<PaymentAccountVO>('/me/payment-accounts', data)

export const updatePaymentAccount = (id: number, data: PaymentAccountSaveRequest) =>
  http.put<PaymentAccountVO>(`/me/payment-accounts/${id}`, data)

export const setDefaultPaymentAccount = (id: number) =>
  http.post<void>(`/me/payment-accounts/${id}/default`)

export const deletePaymentAccount = (id: number) =>
  http.delete<void>(`/me/payment-accounts/${id}`)

// ---------------- 交易内的支付环节 ----------------

/**
 * 买家登记一笔支付。登记即视为进入平台担保（模拟支付网关确认）。
 * 本项目不接受现金交易，因此没有"卖家确认收款"这一步。
 */
export const declarePayment = (tradeId: number, data: TradePaymentCreateRequest) =>
  http.post<TradePaymentVO>(`/trades/${tradeId}/payments`, data)

/** 买家发起退款申请（两步退款第一步） */
export const requestPaymentRefund = (tradeId: number, paymentId: number, reason?: string) =>
  http.post<void>(`/trades/${tradeId}/payments/${paymentId}/refund`, null, { params: { reason } })

/** 卖家同意退款 */
export const confirmPaymentRefund = (tradeId: number, paymentId: number) =>
  http.post<void>(`/trades/${tradeId}/payments/${paymentId}/refund/confirm`)

/** 卖家拒绝退款申请（可附理由，拒绝后退回原状态） */
export const rejectPaymentRefund = (tradeId: number, paymentId: number, reason?: string) =>
  http.post<void>(`/trades/${tradeId}/payments/${paymentId}/refund/reject`, null, { params: { reason } })
