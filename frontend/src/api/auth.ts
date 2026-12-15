import http from '@/utils/request'

export interface LoginRequest {
  username: string
  password: string
}

export interface RegisterRequest {
  username: string
  password: string
  nickname: string
  phone?: string
}

/** 登录成功返回，含 JWT */
export interface LoginResponse {
  token: string
  userId: number
  username: string
  nickname: string
  role: string
  avatar?: string | null
}

/** 当前用户信息，对应后端 UserVO（不含 password 与 status） */
export interface UserInfo {
  id: number
  username: string
  nickname: string
  avatar?: string | null
  phone?: string | null
  role: string
  createdAt?: string
}

export interface ProfileUpdateRequest {
  nickname: string
  avatar?: string | null
  phone?: string | null
}

export interface PasswordUpdateRequest {
  oldPassword: string
  newPassword: string
}

export const login = (data: LoginRequest) =>
  http.post<LoginResponse>('/auth/login', data)

export const register = (data: RegisterRequest) =>
  http.post<void>('/auth/register', data)

export const getCurrentUser = () =>
  http.get<UserInfo>('/auth/me')

/** JWT 无状态，退出由前端丢弃 token 完成，这个调用只为对齐后端接口清单 */
export const logout = () =>
  http.post<void>('/auth/logout')

export const updateProfile = (data: ProfileUpdateRequest) =>
  http.put<UserInfo>('/users/me', data)

export const updatePassword = (data: PasswordUpdateRequest) =>
  http.put<void>('/users/me/password', data)
