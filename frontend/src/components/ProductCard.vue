<script setup lang="ts">
import type { ProductListVO } from '@/api/types'

defineProps<{ product: ProductListVO }>()

const conditionColor = (condition: string) => {
  if (condition === '全新') return '#67c23a'
  if (condition.startsWith('9')) return '#409eff'
  return '#e6a23c'
}
</script>

<template>
  <router-link :to="`/products/${product.id}`" class="product-card">
    <div class="cover">
      <img v-if="product.coverImage" :src="product.coverImage" :alt="product.title" />
      <div v-else class="cover-placeholder">
        <el-icon :size="40"><Picture /></el-icon>
      </div>
      <span class="condition-tag" :style="{ background: conditionColor(product.condition) }">
        {{ product.condition }}
      </span>
    </div>
    <div class="info">
      <h3 class="title">{{ product.title }}</h3>
      <div class="meta">
        <span class="price">&yen;{{ product.price }}</span>
        <el-tag v-if="product.negotiable" size="small" type="info">可议价</el-tag>
      </div>
      <div class="footer">
        <span class="seller">{{ product.sellerNickname || '匿名' }}</span>
        <span class="views">{{ product.viewCount }} 浏览</span>
      </div>
    </div>
  </router-link>
</template>

<style scoped>
.product-card {
  display: block;
  border-radius: 8px;
  overflow: hidden;
  background: #fff;
  border: 1px solid #ebeef5;
  text-decoration: none;
  color: inherit;
  transition: box-shadow 0.2s;
}
.product-card:hover {
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
}
.cover {
  position: relative;
  aspect-ratio: 4 / 3;
  background: #f5f7fa;
  overflow: hidden;
}
.cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.cover-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #c0c4cc;
}
.condition-tag {
  position: absolute;
  top: 8px;
  left: 8px;
  color: #fff;
  font-size: 12px;
  padding: 2px 8px;
  border-radius: 4px;
}
.info {
  padding: 12px;
}
.title {
  font-size: 14px;
  font-weight: 500;
  line-height: 1.4;
  margin: 0 0 8px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}
.price {
  font-size: 18px;
  font-weight: 700;
  color: #f56c6c;
}
.footer {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: #909399;
}
</style>
