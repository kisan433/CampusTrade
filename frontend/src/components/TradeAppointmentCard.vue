<script setup lang="ts">
import type { AppointmentVO } from '@/api/types'

defineProps<{ appointment: AppointmentVO }>()

const statusMap: Record<string, { label: string; type: 'success' | 'warning' | 'danger' | 'info' | '' }> = {
  PENDING: { label: '待确认', type: 'warning' },
  CONFIRMED: { label: '已确认', type: 'success' },
  CANCELLED: { label: '已取消', type: 'danger' },
  EXPIRED: { label: '已过期', type: 'info' },
  COMPLETED: { label: '已完成', type: 'success' },
}
</script>

<template>
  <el-card class="appointment-card" shadow="never">
    <template #header>
      <div class="card-header">
        <span>交易预约</span>
        <el-tag size="small" :type="statusMap[appointment.status]?.type">
          {{ statusMap[appointment.status]?.label }}
        </el-tag>
      </div>
    </template>
    <div class="detail-row">
      <span class="label">交易地点</span>
      <span class="value">{{ appointment.locationName || appointment.locationText || '未指定' }}</span>
    </div>
    <div class="detail-row">
      <span class="label">交易日期</span>
      <span class="value">{{ appointment.tradeDate }}</span>
    </div>
    <div class="detail-row">
      <span class="label">时间段</span>
      <span class="value">{{ appointment.startTime }} ~ {{ appointment.endTime || '未定' }}</span>
    </div>
  </el-card>
</template>

<style scoped>
.appointment-card {
  margin-bottom: 16px;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.detail-row {
  display: flex;
  padding: 8px 0;
  border-bottom: 1px solid #f5f7fa;
  font-size: 14px;
}
.detail-row:last-child {
  border-bottom: none;
}
.label {
  color: #909399;
  width: 80px;
  flex-shrink: 0;
}
.value {
  color: #303133;
}
</style>
