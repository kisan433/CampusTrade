<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { getMyTrades, type TradeQuery } from '@/api/trade'
import type { TradeListVO, TradeRole, TradeStatus } from '@/api/types'

const loading = ref(false)
const trades = ref<TradeListVO[]>([])
const total = ref(0)

const query = reactive<TradeQuery>({
  role: '',
  status: '',
  current: 1,
  size: 10,
})

const roleOptions: { label: string; value: TradeRole | '' }[] = [
  { label: '全部', value: '' },
  { label: '我买到的', value: 'BUYER' },
  { label: '我卖出的', value: 'SELLER' },
]

const statusOptions: { label: string; value: TradeStatus | '' }[] = [
  { label: '全部状态', value: '' },
  { label: '待确认', value: 'PENDING_CONFIRM' },
  { label: '协商中', value: 'NEGOTIATING' },
  { label: '已预约', value: 'RESERVED' },
  { label: '交易中', value: 'MEETING' },
  { label: '已完成', value: 'COMPLETED' },
  { label: '已取消', value: 'CANCELLED' },
  { label: '已过期', value: 'EXPIRED' },
]

const statusType = (s: string) => {
  const map: Record<string, string> = {
    PENDING_CONFIRM: 'warning', NEGOTIATING: '', RESERVED: 'info',
    MEETING: 'info', COMPLETED: 'success', CANCELLED: 'danger', EXPIRED: 'info', REJECTED: 'danger',
  }
  return map[s] || ''
}

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getMyTrades(query)
    trades.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

const handlePageChange = (page: number) => {
  query.current = page
  fetchData()
}

onMounted(fetchData)
</script>

<template>
  <div class="trade-list">
    <h2>我的交易</h2>

    <div class="filter-bar">
      <el-radio-group v-model="query.role" @update:model-value="(v: any) => { query.role = v; query.current = 1; fetchData() }">
        <el-radio-button v-for="opt in roleOptions" :key="opt.value" :value="opt.value">{{ opt.label }}</el-radio-button>
      </el-radio-group>
      <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px; margin-left: 16px" @change="() => { query.current = 1; fetchData() }">
        <el-option v-for="opt in statusOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
      </el-select>
    </div>

    <el-table :data="trades" v-loading="loading" stripe>
      <el-table-column label="商品" min-width="180">
        <template #default="{ row }">
          <router-link :to="`/trades/${row.id}`" class="trade-link">{{ row.productTitle || '未知商品' }}</router-link>
        </template>
      </el-table-column>
      <el-table-column label="角色" width="80">
        <template #default="{ row }">
          <el-tag size="small" :type="row.role === 'BUYER' ? '' : 'warning'">{{ row.role === 'BUYER' ? '买家' : '卖家' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="对方" width="120" prop="counterpartyNickname" />
      <el-table-column label="价格" width="90">
        <template #default="{ row }">
          <span v-if="row.price">&yen;{{ row.price }}</span>
          <span v-else class="muted">-</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="statusType(row.status)">{{ row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="预约日期" width="120" prop="appointmentDate">
        <template #default="{ row }">
          <span>{{ row.appointmentDate || '-' }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="创建时间" width="170" />
    </el-table>

    <el-empty v-if="!loading && trades.length === 0" description="暂无交易" />

    <div class="pagination" v-if="total > query.size!">
      <el-pagination :current-page="query.current" :page-size="query.size" :total="total" layout="prev, pager, next" @current-change="handlePageChange" />
    </div>
  </div>
</template>

<style scoped>
.trade-list h2 {
  margin-bottom: 20px;
}
.filter-bar {
  display: flex;
  align-items: center;
  margin-bottom: 16px;
}
.trade-link {
  color: #409eff;
  text-decoration: none;
}
.trade-link:hover {
  text-decoration: underline;
}
.muted {
  color: #c0c4cc;
}
.pagination {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}
</style>
