<script setup lang="ts">
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminRatings, updateAdminRatingStatus } from '@/api/admin'
import type { AdminRatingQuery, AdminRatingVO } from '@/api/types'

const loading = ref(false)
const ratings = ref<AdminRatingVO[]>([])
const total = ref(0)

const query = reactive<AdminRatingQuery>({
  status: '',
  keyword: '',
  current: 1,
  size: 10,
})

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getAdminRatings(query)
    ratings.value = res.data.records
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
  query.status = ''
  query.keyword = ''
  handleSearch()
}

const handlePageChange = (page: number) => {
  query.current = page
  fetchData()
}

/**
 * 标记违规 / 撤回标记：两个方向都要有入口。
 * 标记会让该评价立刻从信用聚合里剔除（后端按 status=1 聚合），撤回后重新计入。
 */
const handleToggle = async (row: AdminRatingVO) => {
  const markViolation = row.status === 1
  await ElMessageBox.confirm(
    markViolation
      ? '标记违规后，该评价不再计入被评价人的信用聚合。确认标记？'
      : '撤回标记后，该评价会重新计入被评价人的信用聚合。确认撤回？',
    markViolation ? '标记违规' : '撤回标记',
    { confirmButtonText: '确认', cancelButtonText: '取消', type: 'warning' },
  )
  await updateAdminRatingStatus(row.id, markViolation ? 0 : 1)
  ElMessage.success(markViolation ? '已标记违规' : '已撤回标记')
  fetchData()
}

const roleLabel = (role: string) => (role === 'BUYER' ? '买家评卖家' : '卖家评买家')

const scoreText = (row: AdminRatingVO) => {
  const parts = [`总体 ${row.overallScore ?? '-'}`]
  if (row.descriptionScore !== null) parts.push(`描述 ${row.descriptionScore}`)
  if (row.communicationScore !== null) parts.push(`沟通 ${row.communicationScore}`)
  if (row.punctualityScore !== null) parts.push(`守时 ${row.punctualityScore}`)
  return parts.join(' · ')
}

onMounted(fetchData)
</script>

<template>
  <div class="admin-ratings">
    <h2>评价管理</h2>

    <div class="filter-bar">
      <el-select v-model="query.status" placeholder="状态" style="width: 140px">
        <el-option label="全部状态" value="" />
        <el-option label="正常" :value="1" />
        <el-option label="已标记违规" :value="0" />
      </el-select>
      <el-input
        v-model="query.keyword"
        placeholder="搜索评价内容"
        clearable
        style="width: 220px"
        @keyup.enter="handleSearch"
      />
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="handleReset">重置</el-button>
    </div>

    <el-table :data="ratings" v-loading="loading" stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column label="交易单号" width="200" show-overflow-tooltip>
        <template #default="{ row }">{{ row.tradeNo || `交易 #${row.tradeId}` }}</template>
      </el-table-column>
      <el-table-column label="方向" width="110">
        <template #default="{ row }">
          <el-tag size="small" :type="row.raterRole === 'BUYER' ? 'primary' : 'success'">
            {{ roleLabel(row.raterRole) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="评价人 → 被评价人" min-width="170">
        <template #default="{ row }">
          {{ row.raterNickname || '-' }} → {{ row.targetNickname || '-' }}
        </template>
      </el-table-column>
      <el-table-column label="评分" min-width="200" show-overflow-tooltip>
        <template #default="{ row }">{{ scoreText(row) }}</template>
      </el-table-column>
      <el-table-column prop="content" label="评价内容" min-width="200" show-overflow-tooltip>
        <template #default="{ row }">{{ row.content || '-' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 1 ? 'success' : 'danger'">
            {{ row.status === 1 ? '正常' : '已标记违规' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="评价时间" width="170" />
      <el-table-column label="操作" width="110" fixed="right">
        <template #default="{ row }">
          <el-button
            link
            :type="row.status === 1 ? 'danger' : 'success'"
            @click="handleToggle(row)"
          >
            {{ row.status === 1 ? '标记违规' : '撤回标记' }}
          </el-button>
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

    <p class="tip">
      说明：平台不删除评价。违规评价可「标记违规」，标记后不再计入被评价人的信用聚合；
      误判时可以「撤回标记」，撤回后重新计入。用上方状态筛选可只看已标记违规的评价。
    </p>
  </div>
</template>

<style scoped>
.admin-ratings h2 {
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
.tip {
  margin-top: 16px;
  font-size: 12px;
  color: #909399;
}
</style>
