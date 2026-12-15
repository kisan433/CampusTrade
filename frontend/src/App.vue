<script setup lang="ts">
import { onMounted } from 'vue'
import { RouterView } from 'vue-router'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()

// token 持久化在 localStorage，但 userInfo 不持久化。
// 刷新页面后必须补拉一次，否则导航栏昵称、个人中心全是空的，
// 且 isAdmin() 会误判为 false。路由守卫只在管理端路由补拉，覆盖不到这里。
onMounted(() => {
  if (userStore.isLoggedIn()) {
    // token 失效时响应拦截器会清 token 并整页跳转登录页，此处只需吞掉拒绝
    userStore.fetchUserInfo().catch(() => {})
  }
})
</script>

<template>
  <RouterView />
</template>

<style>
* {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}

body {
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif;
  background: #f5f7fa;
  color: #303133;
}
</style>
