<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getProducts } from '@/api/product'
import type { ProductListVO } from '@/api/types'
import type { Category } from '@/api/types'
import { getCategories } from '@/api/category'
import ProductCard from '@/components/ProductCard.vue'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()
const latestProducts = ref<ProductListVO[]>([])
const categories = ref<Category[]>([])

const categoryEmoji: Record<string, string> = {
  数码产品: '📱',
  书籍教材: '📚',
  生活用品: '🧴',
  服装鞋包: '👕',
  运动用品: '⚽',
  学习用品: '✏️',
}

onMounted(async () => {
  try {
    const res = await getProducts({ current: 1, size: 8, sortBy: 'created_at', sortOrder: 'desc' })
    latestProducts.value = res.data.records
  } catch {
    // 首页不阻断渲染
  }
  try {
    const res = await getCategories()
    categories.value = res.data
  } catch {
    // 首页不阻断渲染
  }
})
</script>

<template>
  <div class="home">
    <section class="hero">
      <h2>欢迎来到 CampusTrade</h2>
      <p>校园内当面交易，安全放心</p>
      <div class="hero-actions">
        <el-button type="primary" size="large" @click="$router.push('/products')">浏览商品</el-button>
        <el-button v-if="userStore.isLoggedIn()" size="large" @click="$router.push('/products/publish')">
          发布闲置
        </el-button>
      </div>
    </section>

    <section class="section">
      <div class="section-header">
        <h3>最新上架</h3>
        <router-link to="/products">查看全部 &rarr;</router-link>
      </div>
      <el-row :gutter="16">
        <el-col v-for="p in latestProducts" :key="p.id" :xs="12" :sm="8" :md="6">
          <ProductCard :product="p" />
        </el-col>
      </el-row>
      <el-empty v-if="latestProducts.length === 0" description="暂无商品" />
    </section>

    <section class="section categories">
      <h3>商品分类</h3>
      <el-row :gutter="16">
        <el-col v-for="c in categories" :key="c.id" :xs="12" :sm="8" :md="6">
          <el-card shadow="hover" class="cat-card" @click="$router.push(`/products?categoryId=${c.id}`)">
            <div class="cat-emoji">{{ categoryEmoji[c.name] || '📦' }}</div>
            <div class="cat-name">{{ c.name }}</div>
          </el-card>
        </el-col>
      </el-row>
    </section>
  </div>
</template>

<style scoped>
.hero {
  text-align: center;
  padding: 60px 20px;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  border-radius: 12px;
  color: #fff;
  margin-bottom: 32px;
}
.hero h2 {
  font-size: 28px;
  margin-bottom: 8px;
}
.hero p {
  font-size: 16px;
  opacity: 0.9;
  margin-bottom: 24px;
}
.hero-actions {
  display: flex;
  gap: 12px;
  justify-content: center;
}
.section {
  margin-bottom: 32px;
}
.section-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}
.section-header a {
  color: #409eff;
  text-decoration: none;
  font-size: 14px;
}
.categories h3 {
  margin-bottom: 16px;
}
.categories .el-col {
  margin-bottom: 16px;
}
.cat-card {
  cursor: pointer;
  text-align: center;
  height: 110px;
}
.cat-card :deep(.el-card__body) {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 12px;
}
.cat-emoji {
  font-size: 28px;
  line-height: 1;
}
.cat-name {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 100%;
}
</style>
