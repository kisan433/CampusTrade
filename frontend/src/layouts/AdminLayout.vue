<script setup lang="ts">
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()

const menus = [
  { index: '/admin', label: '管理首页' },
  { index: '/admin/products', label: '商品审核' },
  { index: '/admin/users', label: '用户管理' },
  { index: '/admin/categories', label: '分类管理' },
  { index: '/admin/locations', label: '交易点管理' },
  { index: '/admin/trades', label: '交易管理' },
  { index: '/admin/reports', label: '举报管理' },
  { index: '/admin/ratings', label: '评价管理' },
]
</script>

<template>
  <div class="admin-layout">
    <aside class="sidebar">
      <div class="sidebar-title">管理后台</div>
      <el-menu router :default-active="$route.path" class="sidebar-menu">
        <el-menu-item v-for="menu in menus" :key="menu.index" :index="menu.index">
          {{ menu.label }}
        </el-menu-item>
      </el-menu>
      <div class="sidebar-footer">
        <el-button link type="primary" @click="$router.push('/')">返回前台</el-button>
        <el-button link type="danger" @click="userStore.logout()">退出登录</el-button>
      </div>
    </aside>

    <div class="content">
      <header class="content-header">
        <span>{{ userStore.userInfo?.nickname }}</span>
        <el-tag size="small" type="warning">管理员</el-tag>
      </header>
      <main class="content-body">
        <RouterView />
      </main>
    </div>
  </div>
</template>

<style scoped>
.admin-layout {
  display: flex;
  min-height: 100vh;
}

.sidebar {
  width: 200px;
  flex-shrink: 0;
  background: #fff;
  border-right: 1px solid #ebeef5;
  display: flex;
  flex-direction: column;
}

.sidebar-title {
  height: 60px;
  line-height: 60px;
  text-align: center;
  font-size: 17px;
  font-weight: 700;
  color: #303133;
  border-bottom: 1px solid #ebeef5;
}

.sidebar-menu {
  border-right: none;
  flex: 1;
}

.sidebar-footer {
  padding: 12px;
  border-top: 1px solid #ebeef5;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.content {
  flex: 1;
  min-width: 0;
  background: #f5f7fa;
  display: flex;
  flex-direction: column;
}

.content-header {
  height: 60px;
  background: #fff;
  border-bottom: 1px solid #ebeef5;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
  padding: 0 24px;
  font-size: 14px;
  color: #606266;
}

.content-body {
  flex: 1;
  padding: 20px 24px;
}
</style>
