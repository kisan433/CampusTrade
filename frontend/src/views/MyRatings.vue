<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getMyTrades } from '@/api/trade'
import { getSellerRatings } from '@/api/rating'
import { useUserStore } from '@/stores/user'
import type { RatingVO } from '@/api/types'

const userStore = useUserStore()
const loading = ref(false)
const ratings = ref<RatingVO[]>([])
const total = ref(0)
const current = ref(1)
const ratingsAs = ref<'SELLER' | 'BUYER'>('SELLER')

const fetchData = async () => {
  if (!userStore.userInfo) return
  loading.value = true
  try {
    const res = await getSellerRatings(userStore.userInfo.id, {
      current: current.value,
      size: 10,
      as: ratingsAs.value,
    })
    ratings.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

const handleSwitch = (as: 'SELLER' | 'BUYER') => {
  ratingsAs.value = as
  current.value = 1
  fetchData()
}

const handlePageChange = (page: number) => {
  current.value = page
  fetchData()
}

const raterName = (r: RatingVO) =>
  r.raterRole === 'BUYER' ? (r.buyerNickname || '匿名买家') : (r.sellerNickname || '匿名卖家')
const raterAvatar = (r: RatingVO) =>
  r.raterRole === 'BUYER' ? r.buyerAvatar : r.sellerAvatar

onMounted(fetchData)
</script>

<template>
  <div class="my-ratings">
    <div class="page-header">
      <h2>收到的评价</h2>
      <el-radio-group :model-value="ratingsAs" size="small" @update:model-value="handleSwitch">
        <el-radio-button value="SELLER">作为卖家</el-radio-button>
        <el-radio-button value="BUYER">作为买家</el-radio-button>
      </el-radio-group>
    </div>

    <div v-loading="loading">
      <el-card v-for="r in ratings" :key="r.id" class="rating-card" shadow="never">
        <div class="rating-header">
          <div class="buyer-info">
            <el-avatar :size="32" :src="raterAvatar(r) || undefined">{{ raterName(r).charAt(0) }}</el-avatar>
            <span>{{ raterName(r) }}</span>
          </div>
          <span class="time">{{ r.createdAt }}</span>
        </div>
        <div class="scores">
          <span>总体 <el-rate :model-value="r.overallScore" disabled /></span>
          <span v-if="r.descriptionScore != null">描述 <el-rate :model-value="r.descriptionScore" disabled /></span>
          <span>沟通 <el-rate :model-value="r.communicationScore" disabled /></span>
          <span>守时 <el-rate :model-value="r.punctualityScore" disabled /></span>
        </div>
        <p v-if="r.content" class="content">{{ r.content }}</p>
      </el-card>
    </div>

    <el-empty v-if="!loading && ratings.length === 0" description="暂无评价" />

    <div class="pagination" v-if="total > 10">
      <el-pagination :current-page="current" :page-size="10" :total="total" layout="prev, pager, next" @current-change="handlePageChange" />
    </div>
  </div>
</template>

<style scoped>
.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}
.my-ratings h2 {
  margin-bottom: 0;
}
.rating-card {
  margin-bottom: 12px;
}
.rating-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}
.buyer-info {
  display: flex;
  align-items: center;
  gap: 8px;
}
.time {
  font-size: 12px;
  color: #c0c4cc;
}
.scores {
  display: flex;
  gap: 16px;
  flex-wrap: wrap;
  font-size: 13px;
  margin-bottom: 8px;
}
.scores span {
  display: flex;
  align-items: center;
  gap: 4px;
}
.content {
  font-size: 14px;
  color: #606266;
  line-height: 1.5;
}
.pagination {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}
</style>
