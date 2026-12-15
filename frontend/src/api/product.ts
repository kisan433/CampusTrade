import http, { type PageResult } from '@/utils/request'
import type {
  AdminProductDetailVO,
  ProductAuditRequest,
  ProductDetailVO,
  ProductListVO,
  ProductQuery,
  ProductSaveRequest,
} from './types'

/** 公开商品列表，只返回在售商品 */
export const getProducts = (params: ProductQuery) =>
  http.get<PageResult<ProductListVO>>('/products', { params })

/** 我的商品，可按自己的任意状态筛选 */
export const getMyProducts = (params: ProductQuery) =>
  http.get<PageResult<ProductListVO>>('/products/mine', { params })

/**
 * 商品详情。后端会在此处自增浏览量（卖家看自己的商品不计数），
 * 因此不要为了拿数据而重复调用。
 */
export const getProductDetail = (id: number) =>
  http.get<ProductDetailVO>(`/products/${id}`)

export const createProduct = (data: ProductSaveRequest) =>
  http.post<number>('/products', data)

export const updateProduct = (id: number, data: ProductSaveRequest) =>
  http.put<void>(`/products/${id}`, data)

export const offShelfProduct = (id: number) =>
  http.put<void>(`/products/${id}/off-shelf`)

export const deleteProduct = (id: number) =>
  http.delete<void>(`/products/${id}`)

/** 管理端列表，可传 status=PENDING 取待审核队列 */
export const getAdminProducts = (params: ProductQuery) =>
  http.get<PageResult<ProductListVO>>('/admin/products', { params })

export const getAdminProductDetail = (id: number) =>
  http.get<AdminProductDetailVO>(`/admin/products/${id}`)

export const auditProduct = (id: number, data: ProductAuditRequest) =>
  http.post<void>(`/admin/products/${id}/audit`, data)
