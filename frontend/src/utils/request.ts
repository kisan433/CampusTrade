import axios, { type AxiosRequestConfig, type AxiosResponse } from 'axios'
import { ElMessage } from 'element-plus'

/** 后端统一返回结构，对应 com.example.campus.common.Result */
export interface Result<T = unknown> {
  code: number
  message: string
  data: T
}

/** 后端统一分页结构，对应 com.example.campus.common.PageResult */
export interface PageResult<T> {
  records: T[]
  total: number
  current: number
  size: number
}

const instance = axios.create({
  // 走 vite 代理，不硬编码后端地址，避免绕过代理引发 CORS
  baseURL: '/api',
  timeout: 15000,
})

instance.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

instance.interceptors.response.use(
  (response) => {
    const res = response.data as Result
    // 后端已让 HTTP 状态码与 body.code 保持一致，正常不会走到这里；
    // 但控制器直接返回 Result.error(...) 时仍是 HTTP 200，所以保留这层兜底
    if (res.code !== 200) {
      ElMessage.error(res.message || '请求失败')
      return Promise.reject(new Error(res.message || '请求失败'))
    }
    // 向上抛 Result 本体而不是 AxiosResponse，调用方直接拿 res.data
    return res as unknown as AxiosResponse
  },
  (error) => {
    const status = error.response?.status
    const message = (error.response?.data as Result | undefined)?.message

    if (status === 401) {
      localStorage.removeItem('token')
      ElMessage.error(message || '未登录或登录已过期')
      // 会话已失效，整页重载到登录页。这里刻意不 import router：
      // router → stores/user → api/auth → utils/request 已是现存引用环，
      // 再加一条反向边会让模块初始化顺序变脆。
      if (window.location.pathname !== '/login') {
        // 带上回跳地址：token 过期或账号被禁用后，登录成功可以直接回到刚才的页面
        const redirect = encodeURIComponent(window.location.pathname + window.location.search)
        window.location.assign(`/login?redirect=${redirect}`)
      }
    } else if (status === 403) {
      ElMessage.error(message || '没有权限访问')
    } else {
      ElMessage.error(message || error.message || '网络错误')
    }
    return Promise.reject(error)
  },
)

/**
 * 拦截器返回的是 Result 本体，但 axios 的类型签名仍声明为 AxiosResponse。
 * 这层薄包装把类型说清楚，调用方不必依赖"两边恰好都有 data 字段"来蒙对。
 */
const asResult = <T>(promise: Promise<unknown>) => promise as Promise<Result<T>>

const http = {
  get: <T>(url: string, config?: AxiosRequestConfig) =>
    asResult<T>(instance.get(url, config)),
  post: <T>(url: string, data?: unknown, config?: AxiosRequestConfig) =>
    asResult<T>(instance.post(url, data, config)),
  put: <T>(url: string, data?: unknown, config?: AxiosRequestConfig) =>
    asResult<T>(instance.put(url, data, config)),
  delete: <T>(url: string, config?: AxiosRequestConfig) =>
    asResult<T>(instance.delete(url, config)),
}

export default http
