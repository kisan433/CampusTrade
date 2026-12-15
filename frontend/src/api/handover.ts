import http from '@/utils/request'
import type { HandoverCodeVO, HandoverRedeemRequest, HandoverVO } from './types'

/**
 * 当面交割验证接口。
 *
 * 这套接口解决的是"声明无法验证"的问题：原本交易完成只看双方的
 * 确认声明，而卖家谎称已交付、买家谎称未收到时陈述对称，管理员无从裁定。
 * 现在交割必须先由卖家出码、买家当面核销，核销记录即交割发生的客观凭据。
 *
 * 注意：**没有查询交割码明文的接口**——码只在出码响应里返回一次，库中只有哈希。
 */

/** 卖家生成（或重新生成）交割码；重新生成会让旧码立即失效 */
export const issueHandoverCode = (tradeId: number) =>
  http.post<HandoverCodeVO>(`/trades/${tradeId}/handover/code`)

/** 买家当面核销交割码；核销成功即视为交割成立 */
export const redeemHandover = (tradeId: number, data: HandoverRedeemRequest) =>
  http.post<HandoverVO>(`/trades/${tradeId}/handover/redeem`, data)

/** 查看本交易的交割状态（交易双方可访问） */
export const getHandover = (tradeId: number) =>
  http.get<HandoverVO>(`/trades/${tradeId}/handover`)
