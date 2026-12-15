import http, { type PageResult } from '@/utils/request'
import type { ProductListVO } from './types'

/** 我的收藏，按收藏时间倒序 */
export const getFavorites = (params?: { current?: number; size?: number }) =>
  http.get<PageResult<ProductListVO>>('/favorites', { params })

export const addFavorite = (productId: number) =>
  http.post<void>(`/favorites/${productId}`)

export const removeFavorite = (productId: number) =>
  http.delete<void>(`/favorites/${productId}`)
