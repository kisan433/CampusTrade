<script setup lang="ts">
import type { ProposalVO, TradeMessageVO } from '@/api/types'

defineProps<{
  proposals: ProposalVO[]
  messages: TradeMessageVO[]
}>()

interface TimelineItem {
  timestamp: string
  type: 'proposal' | 'message' | 'system'
  label: string
  content: string
  color: string
}

const buildTimeline = (proposals: ProposalVO[], messages: TradeMessageVO[]): TimelineItem[] => {
  const items: TimelineItem[] = [
    ...proposals.map((p): TimelineItem => ({
      timestamp: p.createdAt,
      type: 'proposal',
      label: `${p.proposerNickname || '未知'} 提出了方案`,
      content: `¥${p.price} · ${p.tradeDate} ${p.tradeTimeStart}${p.locationName ? ' · ' + p.locationName : ''}`,
      color: p.status === 'ACCEPTED' ? '#67c23a' : p.status === 'REJECTED' ? '#f56c6c' : '#409eff',
    })),
    ...messages.map((m): TimelineItem => ({
      timestamp: m.createdAt,
      type: m.messageType === 'SYSTEM' ? 'system' : 'message',
      label: m.messageType === 'SYSTEM' ? '系统通知' : (m.senderNickname || '未知'),
      content: m.content || '',
      color: m.messageType === 'SYSTEM' ? '#909399' : '#e6a23c',
    })),
  ]
  return items.sort((a, b) => new Date(a.timestamp).getTime() - new Date(b.timestamp).getTime())
}
</script>

<template>
  <el-timeline class="trade-timeline">
    <el-timeline-item
      v-for="(item, index) in buildTimeline(proposals, messages)"
      :key="index"
      :timestamp="item.timestamp"
      :color="item.color"
      placement="top"
    >
      <div class="timeline-content">
        <div class="timeline-label">{{ item.label }}</div>
        <div class="timeline-text">{{ item.content }}</div>
      </div>
    </el-timeline-item>
  </el-timeline>
</template>

<style scoped>
.trade-timeline {
  padding: 12px 0;
}
.timeline-label {
  font-weight: 500;
  margin-bottom: 4px;
}
.timeline-text {
  font-size: 13px;
  color: #606266;
}
</style>
