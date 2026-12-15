import http, { type PageResult } from '@/utils/request'
import type { RatingCreateRequest, RatingVO, SellerCreditVO } from './types'

/** 用户信用聚合。as=SELLER（默认）作为卖家的信用，as=BUYER 作为买家的信用。游客可访问 */
export const getSellerCredit = (sellerId: number, as: 'SELLER' | 'BUYER' = 'SELLER') =>
  http.get<SellerCreditVO>(`/users/${sellerId}/credit`, { params: { as } })

/** 某用户收到的评价，分页，按时间倒序。as=SELLER（默认）作为卖家收到的，as=BUYER 作为买家收到的。游客可访问 */
export const getSellerRatings = (
  sellerId: number,
  params?: { current?: number; size?: number; as?: 'SELLER' | 'BUYER' },
) => http.get<PageResult<RatingVO>>(`/users/${sellerId}/ratings`, { params })

/**
 * 买家评价卖家。资格由后端校验：
 * 必须是本交易买家、交易已 COMPLETED、且该交易尚未评价过。
 */
export const createRating = (tradeId: number, data: RatingCreateRequest) =>
  http.post<number>(`/trades/${tradeId}/rating`, data)
