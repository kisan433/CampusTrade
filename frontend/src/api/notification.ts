import http, { type PageResult } from '@/utils/request'
import type { NotificationVO } from './types'

/** 我的站内通知，unreadOnly=true 只看未读 */
export const getNotifications = (params: {
  unreadOnly?: boolean
  current?: number
  size?: number
}) => http.get<PageResult<NotificationVO>>('/notifications', { params })

/** 未读数，供顶栏红点短轮询 */
export const getUnreadCount = () =>
  http.get<number>('/notifications/unread-count')

export const markNotificationRead = (id: number) =>
  http.post<void>(`/notifications/${id}/read`)

/** 全部标记已读，返回本次影响的条数 */
export const markAllNotificationsRead = () =>
  http.post<number>('/notifications/read-all')
