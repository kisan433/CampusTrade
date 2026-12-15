<script setup lang="ts">
import type { ProposalVO } from '@/api/types'

defineProps<{
  proposal: ProposalVO
  isLatest?: boolean
}>()

const statusMap: Record<string, { label: string; type: 'success' | 'warning' | 'danger' | 'info' | '' }> = {
  PROPOSED: { label: '待处理', type: 'warning' },
  ACCEPTED: { label: '已接受', type: 'success' },
  REJECTED: { label: '已拒绝', type: 'danger' },
  SUPERSEDED: { label: '已替代', type: 'info' },
  CANCELLED: { label: '已取消', type: 'info' },
}
</script>

<template>
  <div class="proposal-card" :class="{ 'is-latest': isLatest }">
    <div class="proposal-header">
      <span class="proposer">
        {{ proposal.proposerNickname || '未知' }}
        <el-tag size="small" :type="proposal.proposerIsBuyer ? '' : 'warning'">
          {{ proposal.proposerIsBuyer ? '买家' : '卖家' }}
        </el-tag>
      </span>
      <el-tag size="small" :type="statusMap[proposal.status]?.type">
        {{ statusMap[proposal.status]?.label }}
      </el-tag>
    </div>
    <div class="proposal-body">
      <div class="field">
        <span class="label">价格</span>
        <span class="value price">&yen;{{ proposal.price }}</span>
      </div>
      <div class="field">
        <span class="label">交易日期</span>
        <span class="value">{{ proposal.tradeDate }}</span>
      </div>
      <div class="field">
        <span class="label">时间段</span>
        <span class="value">{{ proposal.tradeTimeStart }} ~ {{ proposal.tradeTimeEnd || '未定' }}</span>
      </div>
      <div class="field" v-if="proposal.locationName || proposal.locationText">
        <span class="label">地点</span>
        <span class="value">{{ proposal.locationName || proposal.locationText }}</span>
      </div>
      <div class="field" v-if="proposal.message">
        <span class="label">留言</span>
        <span class="value">{{ proposal.message }}</span>
      </div>
      <div class="field" v-if="proposal.payChannel || proposal.payTiming || proposal.depositAmount">
        <span class="label">支付约定</span>
        <span class="value">
          {{ proposal.payChannelLabel || '渠道不限' }}
          · {{ proposal.payTimingLabel || '时机不限' }}
          · {{ proposal.depositAmount ? `定金/订金 ¥${proposal.depositAmount}` : '全款' }}
        </span>
      </div>
    </div>
    <div class="proposal-time">{{ proposal.createdAt }}</div>
  </div>
</template>

<style scoped>
.proposal-card {
  border: 1px solid #ebeef5;
  border-radius: 8px;
  padding: 16px;
  background: #fff;
}
.proposal-card.is-latest {
  border-color: #409eff;
  background: #ecf5ff;
}
.proposal-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}
.proposer {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 500;
}
.proposal-body {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.field {
  display: flex;
  gap: 12px;
  font-size: 14px;
}
.field .label {
  color: #909399;
  min-width: 60px;
}
.field .value {
  color: #303133;
}
.price {
  color: #f56c6c;
  font-weight: 700;
}
.proposal-time {
  margin-top: 8px;
  font-size: 12px;
  color: #c0c4cc;
}
</style>
