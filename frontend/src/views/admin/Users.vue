<script setup lang="ts">
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminUsers, updateAdminUserStatus } from '@/api/admin'
import type { AdminUserQuery, AdminUserVO } from '@/api/types'

const loading = ref(false)
const users = ref<AdminUserVO[]>([])
const total = ref(0)

const query = reactive<AdminUserQuery>({
  keyword: '',
  role: '',
  status: '',
  current: 1,
  size: 10,
})

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getAdminUsers(query)
    users.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  query.current = 1
  fetchData()
}

const handleReset = () => {
  query.keyword = ''
  query.role = ''
  query.status = ''
  handleSearch()
}

const handleToggle = async (row: AdminUserVO) => {
  const disable = row.status === 1
  await ElMessageBox.confirm(
    disable
      ? `禁用后 ${row.nickname} 将无法登录，已发布的商品也不再可交易。确认禁用？`
      : `确认恢复 ${row.nickname} 的账号？`,
    disable ? '禁用账号' : '恢复账号',
    { confirmButtonText: '确认', cancelButtonText: '取消', type: 'warning' },
  )
  await updateAdminUserStatus(row.id, disable ? 0 : 1)
  ElMessage.success(disable ? '已禁用' : '已恢复')
  fetchData()
}

const handlePageChange = (page: number) => {
  query.current = page
  fetchData()
}

onMounted(fetchData)
</script>

<template>
  <div class="admin-users">
    <h2>用户管理</h2>

    <div class="filter-bar">
      <el-input
        v-model="query.keyword"
        placeholder="搜索账号或昵称"
        clearable
        style="width: 200px"
        @keyup.enter="handleSearch"
      />
      <el-select v-model="query.role" placeholder="角色" style="width: 120px">
        <el-option label="全部角色" value="" />
        <el-option label="普通用户" value="USER" />
        <el-option label="管理员" value="ADMIN" />
      </el-select>
      <el-select v-model="query.status" placeholder="状态" style="width: 120px">
        <el-option label="全部状态" value="" />
        <el-option label="启用" :value="1" />
        <el-option label="禁用" :value="0" />
      </el-select>
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="handleReset">重置</el-button>
    </div>

    <el-table :data="users" v-loading="loading" stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="username" label="账号" width="130" />
      <el-table-column prop="nickname" label="昵称" width="130" />
      <el-table-column prop="phone" label="手机号" width="140">
        <template #default="{ row }">{{ row.phone || '-' }}</template>
      </el-table-column>
      <el-table-column label="角色" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="row.role === 'ADMIN' ? 'warning' : 'info'">
            {{ row.role === 'ADMIN' ? '管理员' : '用户' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 1 ? 'success' : 'danger'">
            {{ row.status === 1 ? '启用' : '禁用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="注册时间" width="170" />
      <el-table-column label="操作" width="110" fixed="right">
        <template #default="{ row }">
          <!-- 管理员账号不能在这里改状态，后端也会拒绝，这里直接不显示入口 -->
          <el-button
            v-if="row.role !== 'ADMIN'"
            link
            :type="row.status === 1 ? 'danger' : 'success'"
            @click="handleToggle(row)"
          >
            {{ row.status === 1 ? '禁用' : '恢复' }}
          </el-button>
          <span v-else class="muted">-</span>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination" v-if="total > (query.size || 10)">
      <el-pagination
        :current-page="query.current"
        :page-size="query.size"
        :total="total"
        layout="prev, pager, next"
        @current-change="handlePageChange"
      />
    </div>
  </div>
</template>

<style scoped>
.admin-users h2 {
  margin-bottom: 20px;
}
.filter-bar {
  display: flex;
  gap: 12px;
  margin-bottom: 16px;
}
.pagination {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}
.muted {
  color: #c0c4cc;
}
</style>
