import http from '@/utils/request'
import type { CampusTradeLocation, Category } from './types'

/** 启用状态的分类，按 sort 升序 */
export const getCategories = () =>
  http.get<Category[]>('/categories')

/** 启用状态的校园交易点，可按校区与区域过滤 */
export const getLocations = (params?: { campus?: string; area?: string }) =>
  http.get<CampusTradeLocation[]>('/locations', { params })

/** 去重后的校区列表，供级联选择第一级使用 */
export const getCampuses = () =>
  http.get<string[]>('/locations/campuses')
