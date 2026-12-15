<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  getNotifications, getUnreadCount, markAllNotificationsRead, markNotificationRead,
} from '@/api/notification'
import type { NotificationVO } from '@/api/types'

const router = useRouter()
const unread = ref(0)
const items = ref<NotificationVO[]>([])
const loading = ref(false)
const visible = ref(false)
let pollTimer: number | undefined

const POLL_INTERVAL_MS = 30000

const refreshUnread = async () => {
  try {
    unread.value = (await getUnreadCount()).data
  } catch {
    // 未读数拉取失败不该打扰用户，静默等待下一次轮询
  }
}

const stopPolling = () => {
  if (pollTimer !== undefined) {
    window.clearInterval(pollTimer)
    pollTimer = undefined
  }
}

const startPolling = () => {
  stopPolling()
  // 页面切到后台时不用轮询未读数，切回来再恢复
  if (document.hidden) return
  pollTimer = window.setInterval(refreshUnread, POLL_INTERVAL_MS)
}

// 前后台切换：切走停轮询，切回来立刻刷新一次未读数再恢复
const handleVisibilityChange = () => {
  if (document.hidden) {
    stopPolling()
  } else {
    refreshUnread()
    startPolling()
  }
}

const loadList = async () => {
  loading.value = true
  try {
    const res = await getNotifications({ current: 1, size: 10 })
    items.value = res.data.records
  } finally {
    loading.value = false
  }
}

const handleShow = async () => {
  await loadList()
}

const handleClick = async (item: NotificationVO) => {
  if (!item.read) {
    await markNotificationRead(item.id)
    refreshUnread()
  }
  item.read = true
  visible.value = false
  // 目前只有交易类通知，跳交易详情；新增类型时在这里补分支
  if (item.bizType === 'TRADE' && item.bizId) {
    router.push(`/trades/${item.bizId}`)
  }
}

const handleReadAll = async () => {
  await markAllNotificationsRead()
  await Promise.all([refreshUnread(), loadList()])
}

/** 通知时间只显示到分钟，列表里不需要秒 */
const timeText = (value: string) => value?.replace('T', ' ').slice(5, 16) ?? ''

onMounted(() => {
  refreshUnread()
  // 未读数用 30 秒轮询：比交易详情的 5 秒宽松，避免每个页面都在打接口
  startPolling()
  document.addEventListener('visibilitychange', handleVisibilityChange)
})

onUnmounted(() => {
  document.removeEventListener('visibilitychange', handleVisibilityChange)
  stopPolling()
})
</script>

<template>
  <el-popover
    v-model:visible="visible"
    placement="bottom-end"
    :width="320"
    trigger="click"
    @show="handleShow"
  >
    <template #reference>
      <el-badge :value="unread" :hidden="unread === 0" :max="99" class="bell-badge">
        <el-button link class="bell-button" aria-label="站内通知">
          <el-icon :size="18"><Bell /></el-icon>
        </el-button>
      </el-badge>
    </template>

    <div class="notify-header">
      <span>站内通知</span>
      <el-button v-if="unread > 0" link type="primary" size="small" @click="handleReadAll">
        全部已读
      </el-button>
    </div>

    <div v-loading="loading" class="notify-list">
      <el-empty v-if="!loading && items.length === 0" description="暂无通知" :image-size="60" />
      <div
        v-for="item in items"
        :key="item.id"
        class="notify-item"
        :class="{ unread: !item.read }"
        @click="handleClick(item)"
      >
        <div class="notify-title">
          <span class="dot" v-if="!item.read"></span>
          {{ item.title }}
        </div>
        <div class="notify-content">{{ item.content }}</div>
        <div class="notify-time">{{ timeText(item.createdAt) }}</div>
      </div>
    </div>
  </el-popover>
</template>

<style scoped>
.bell-badge {
  display: inline-flex;
}
.bell-button {
  color: #fff;
  padding: 4px;
}
.bell-button:hover {
  color: #ffd666;
}
.notify-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
  color: #303133;
  padding-bottom: 8px;
  border-bottom: 1px solid #ebeef5;
}
.notify-list {
  max-height: 320px;
  overflow-y: auto;
}
.notify-item {
  padding: 10px 4px;
  border-bottom: 1px solid #f5f7fa;
  cursor: pointer;
}
.notify-item:hover {
  background: #f5f7fa;
}
.notify-item.unread .notify-title {
  font-weight: 600;
  color: #303133;
}
.notify-title {
  font-size: 13px;
  color: #606266;
  display: flex;
  align-items: center;
  gap: 6px;
}
.dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #f56c6c;
  flex-shrink: 0;
}
.notify-content {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
  line-height: 1.5;
}
.notify-time {
  font-size: 12px;
  color: #c0c4cc;
  margin-top: 4px;
}
</style>
