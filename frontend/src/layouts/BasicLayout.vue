<script setup lang="ts">
import { computed } from 'vue'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import NotificationBell from '@/components/NotificationBell.vue'

const userStore = useUserStore()

const loggedIn = computed(() => userStore.isLoggedIn())
const nickname = computed(() => userStore.userInfo?.nickname || '')
const isAdmin = computed(() => userStore.isAdmin())

const handleLogout = () => {
  userStore.logout()
  ElMessage.success('已退出登录')
}
</script>

<template>
  <div class="layout">
    <header class="header">
      <div class="header-inner">
        <router-link to="/" class="logo">CampusTrade</router-link>

        <nav class="nav">
          <router-link to="/">首页</router-link>
          <router-link to="/products">商品列表</router-link>

          <template v-if="loggedIn">
            <router-link to="/products/publish">发布商品</router-link>
            <router-link to="/trades">我的交易</router-link>
            <router-link to="/favorites">我的收藏</router-link>
            <router-link to="/profile">个人中心</router-link>
            <router-link v-if="isAdmin" to="/admin" class="admin-entry">管理后台</router-link>
          </template>
        </nav>

        <div class="actions">
          <template v-if="loggedIn">
            <NotificationBell />
            <span class="greeting">你好，{{ nickname }}</span>
            <el-button size="small" type="danger" plain @click="handleLogout">退出</el-button>
          </template>
          <template v-else>
            <el-button size="small" @click="$router.push('/login')">登录</el-button>
            <el-button size="small" type="primary" @click="$router.push('/register')">注册</el-button>
          </template>
        </div>
      </div>
    </header>

    <main class="main">
      <RouterView />
    </main>

    <footer class="footer">
      CampusTrade 校园二手交易平台 · 校园内当面交易 · 请优先选择公共区域
    </footer>
  </div>
</template>

<style scoped>
.layout {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
}

.header {
  background: #409eff;
  color: #fff;
  position: sticky;
  top: 0;
  z-index: 100;
}

.header-inner {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 20px;
  height: 60px;
  display: flex;
  align-items: center;
  gap: 24px;
}

.logo {
  font-size: 20px;
  font-weight: 700;
  color: #fff;
  text-decoration: none;
  white-space: nowrap;
}

.nav {
  display: flex;
  gap: 18px;
  align-items: center;
  flex: 1;
  flex-wrap: wrap;
}

.nav a {
  color: rgba(255, 255, 255, 0.88);
  text-decoration: none;
  font-size: 14px;
  white-space: nowrap;
}

.nav a:hover {
  color: #fff;
}

.nav a.router-link-active {
  color: #fff;
  font-weight: 600;
}

.admin-entry {
  color: #ffd666 !important;
}

.actions {
  display: flex;
  align-items: center;
  gap: 12px;
  white-space: nowrap;
}

.greeting {
  font-size: 14px;
  color: #fff;
}

.main {
  flex: 1;
  width: 100%;
  max-width: 1200px;
  margin: 0 auto;
  padding: 24px 20px;
}

.footer {
  border-top: 1px solid #ebeef5;
  padding: 16px 20px;
  text-align: center;
  font-size: 12px;
  color: #909399;
}
</style>
