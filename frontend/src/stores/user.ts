import { defineStore } from 'pinia'
import { ref } from 'vue'
import router from '@/router'
import {
  login,
  register,
  getCurrentUser,
  type LoginRequest,
  type RegisterRequest,
  type UserInfo,
} from '@/api/auth'

export const useUserStore = defineStore('user', () => {
  const token = ref<string>(localStorage.getItem('token') || '')
  const userInfo = ref<UserInfo | null>(null)

  const userLogin = async (data: LoginRequest) => {
    const res = await login(data)
    token.value = res.data.token
    localStorage.setItem('token', res.data.token)
    // 登录接口返回的是 LoginResponse（含 token、userId），
    // 与 /auth/me 的 UserInfo 字段名不同，这里显式对齐而不是直接赋值
    userInfo.value = {
      id: res.data.userId,
      username: res.data.username,
      nickname: res.data.nickname,
      avatar: res.data.avatar,
      role: res.data.role,
    }
    return res.data
  }

  const userRegister = async (data: RegisterRequest) => {
    await register(data)
  }

  let inFlight: Promise<void> | null = null

  const fetchUserInfo = async () => {
    if (!token.value) return
    // App.vue 启动补拉与路由守卫的管理端补拉可能同时触发，
    // 复用同一个在途请求，避免重复打 /auth/me
    if (inFlight) return inFlight
    inFlight = getCurrentUser()
      .then((res) => {
        userInfo.value = res.data
      })
      .finally(() => {
        inFlight = null
      })
    return inFlight
  }

  const logout = () => {
    token.value = ''
    userInfo.value = null
    localStorage.removeItem('token')
    router.push('/login')
  }

  /**
   * 下面两个刻意保持函数形态而非 computed：
   * 路由守卫与各页面的调用点都是 isAdmin() / isLoggedIn() 的函数写法。
   */
  const isLoggedIn = () => !!token.value

  const isAdmin = () => userInfo.value?.role === 'ADMIN'

  return {
    token,
    userInfo,
    userLogin,
    userRegister,
    fetchUserInfo,
    logout,
    isLoggedIn,
    isAdmin,
  }
})
