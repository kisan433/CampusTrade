<script setup lang="ts">
import type { SellerCreditVO } from '@/api/types'

defineProps<{ seller: SellerCreditVO }>()

const formatRate = (rate: number) => `${rate.toFixed(0)}%`
</script>

<template>
  <div class="seller-card">
    <router-link :to="`/users/${seller.sellerId}`" class="seller-header">
      <el-avatar :size="36" :src="seller.avatar || undefined">
        {{ seller.nickname?.charAt(0) || '?' }}
      </el-avatar>
      <span class="nickname">{{ seller.nickname || '匿名用户' }}</span>
    </router-link>
    <div class="stats">
      <div class="stat-item">
        <span class="stat-value">{{ seller.avgScore.toFixed(1) }}</span>
        <span class="stat-label">平均评分</span>
      </div>
      <div class="stat-item">
        <span class="stat-value">{{ seller.ratingCount }}</span>
        <span class="stat-label">评价数</span>
      </div>
      <div class="stat-item">
        <span class="stat-value">{{ seller.completedTrades }}</span>
        <span class="stat-label">成交数</span>
      </div>
      <div class="stat-item">
        <span class="stat-value">{{ formatRate(seller.goodRate) }}</span>
        <span class="stat-label">好评率</span>
      </div>
    </div>
  </div>
</template>

<style scoped>
.seller-card {
  background: #f5f7fa;
  border-radius: 8px;
  padding: 16px;
}
.seller-header {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
  text-decoration: none;
  cursor: pointer;
}
.seller-header:hover .nickname {
  color: #409eff;
}
.nickname {
  font-size: 15px;
  font-weight: 500;
}
.stats {
  display: flex;
  gap: 12px;
}
.stat-item {
  flex: 1;
  text-align: center;
}
.stat-value {
  display: block;
  font-size: 16px;
  font-weight: 700;
  color: #409eff;
}
.stat-label {
  font-size: 12px;
  color: #909399;
}
</style>
