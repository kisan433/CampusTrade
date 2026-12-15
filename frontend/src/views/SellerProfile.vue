<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { getSellerCredit, getSellerRatings } from '@/api/rating'
import { getProducts } from '@/api/product'
import type { SellerCreditVO, RatingVO, ProductListVO } from '@/api/types'
import SellerRatingCard from '@/components/SellerRatingCard.vue'
import ProductCard from '@/components/ProductCard.vue'

const route = useRoute()
const loading = ref(true)
const creditSeller = ref<SellerCreditVO | null>(null)
const creditBuyer = ref<SellerCreditVO | null>(null)
const ratingsAs = ref<'SELLER' | 'BUYER'>('SELLER')
const ratings = ref<RatingVO[]>([])
const products = ref<ProductListVO[]>([])

const fetchRatings = async (as: 'SELLER' | 'BUYER') => {
  const id = Number(route.params.id)
  const r = await getSellerRatings(id, { current: 1, size: 10, as })
  ratings.value = r.data.records
}

const handleSwitchRatings = (as: 'SELLER' | 'BUYER') => {
  ratingsAs.value = as
  fetchRatings(as).catch(() => {})
}

onMounted(async () => {
  const id = Number(route.params.id)
  try {
    const [cs, cb, p] = await Promise.all([
      getSellerCredit(id, 'SELLER'),
      getSellerCredit(id, 'BUYER'),
      getProducts({ sellerId: id, current: 1, size: 12 }),
    ])
    creditSeller.value = cs.data
    creditBuyer.value = cb.data
    products.value = p.data.records
    await fetchRatings('SELLER')
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div class="seller-profile" v-loading="loading">
    <h2>用户主页</h2>

    <el-row :gutter="16" class="credit-row">
      <el-col :xs="24" :md="12">
        <h4>作为卖家的信用</h4>
        <SellerRatingCard v-if="creditSeller" :seller="creditSeller" />
      </el-col>
      <el-col :xs="24" :md="12">
        <h4>作为买家的信用</h4>
        <SellerRatingCard v-if="creditBuyer" :seller="creditBuyer" />
      </el-col>
    </el-row>

    <section class="section">
      <h3>TA 的在售商品</h3>
      <el-row :gutter="16">
        <el-col v-for="p in products" :key="p.id" :xs="12" :sm="8" :md="6">
          <ProductCard :product="p" />
        </el-col>
      </el-row>
      <el-empty v-if="products.length === 0" description="暂无在售商品" />
    </section>

    <section class="section">
      <div class="section-header">
        <h3>TA 收到的评价</h3>
        <el-radio-group :model-value="ratingsAs" size="small" @update:model-value="handleSwitchRatings">
          <el-radio-button value="SELLER">作为卖家</el-radio-button>
          <el-radio-button value="BUYER">作为买家</el-radio-button>
        </el-radio-group>
      </div>
      <div v-for="r in ratings" :key="r.id" class="rating-item">
        <div class="rating-header">
          <span class="buyer">
            {{ r.raterRole === 'BUYER' ? (r.buyerNickname || '匿名买家') : (r.sellerNickname || '匿名卖家') }}
          </span>
          <el-rate :model-value="r.overallScore" disabled size="small" />
          <span class="date">{{ r.createdAt }}</span>
        </div>
        <div class="rating-scores">
          <template v-if="r.descriptionScore != null">描述 {{ r.descriptionScore }} · </template>
          沟通 {{ r.communicationScore }} · 守时 {{ r.punctualityScore }}
        </div>
        <p v-if="r.content" class="rating-content">{{ r.content }}</p>
      </div>
      <el-empty v-if="ratings.length === 0" description="暂无评价" />
    </section>
  </div>
</template>

<style scoped>
.seller-profile h2 {
  margin-bottom: 20px;
}
.credit-row {
  margin-bottom: 28px;
}
.credit-row h4 {
  margin-bottom: 10px;
  font-size: 14px;
  color: #606266;
}
.credit-row .el-col {
  margin-bottom: 16px;
}
.section {
  margin-bottom: 28px;
}
.section-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14px;
}
.section h3 {
  margin-bottom: 14px;
}
.section-header h3 {
  margin-bottom: 0;
}
.rating-item {
  background: #fff;
  border: 1px solid #ebeef5;
  border-radius: 8px;
  padding: 14px 16px;
  margin-bottom: 12px;
}
.rating-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 6px;
}
.buyer {
  font-weight: 600;
  font-size: 14px;
}
.date {
  margin-left: auto;
  font-size: 12px;
  color: #909399;
}
.rating-scores {
  font-size: 12px;
  color: #909399;
  margin-bottom: 6px;
}
.rating-content {
  font-size: 14px;
  color: #606266;
  line-height: 1.6;
}
</style>
