<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getMyTrades } from '@/api/trade'
import type { TradeListVO } from '@/api/types'

const loading = ref(false)
const appointments = ref<(TradeListVO & { appointmentLocation: string | null })[]>([])

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getMyTrades({ status: 'RESERVED', size: 50 })
    appointments.value = res.data.records
  } finally {
    loading.value = false
  }
}

onMounted(fetchData)
</script>

<template>
  <div class="appointments">
    <h2>我的预约</h2>

    <el-table :data="appointments" v-loading="loading" stripe>
      <el-table-column label="交易编号" prop="tradeNo" width="180" />
      <el-table-column label="商品" min-width="180">
        <template #default="{ row }">
          <router-link :to="`/trades/${row.id}`" class="trade-link">{{ row.productTitle }}</router-link>
        </template>
      </el-table-column>
      <el-table-column label="角色" width="80">
        <template #default="{ row }">
          <el-tag size="small" :type="row.role === 'BUYER' ? '' : 'warning'">{{ row.role === 'BUYER' ? '买家' : '卖家' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="预约日期" prop="appointmentDate" width="120" />
      <el-table-column label="地点" prop="appointmentLocation" min-width="150">
        <template #default="{ row }">{{ row.appointmentLocation || '-' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="100">
        <template #default="{ row }">
          <el-button link type="primary" @click="$router.push(`/trades/${row.id}`)">查看</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-empty v-if="!loading && appointments.length === 0" description="暂无预约" />
  </div>
</template>

<style scoped>
.appointments h2 {
  margin-bottom: 20px;
}
.trade-link {
  color: #409eff;
  text-decoration: none;
}
.trade-link:hover {
  text-decoration: underline;
}
</style>
