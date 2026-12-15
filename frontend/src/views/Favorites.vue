<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getFavorites, removeFavorite } from '@/api/favorite'
import type { ProductListVO } from '@/api/types'
import ProductCard from '@/components/ProductCard.vue'

const loading = ref(false)
const products = ref<ProductListVO[]>([])
const total = ref(0)
const current = ref(1)
const pageSize = 12

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getFavorites({ current: current.value, size: pageSize })
    products.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

const handleRemove = async (id: number) => {
  await removeFavorite(id)
  ElMessage.success('已取消收藏')
  fetchData()
}

const handlePageChange = (page: number) => {
  current.value = page
  fetchData()
}

onMounted(fetchData)
</script>

<template>
  <div class="favorites">
    <h2>我的收藏</h2>

    <el-row :gutter="16" v-loading="loading">
      <el-col v-for="p in products" :key="p.id" :xs="12" :sm="8" :md="6">
        <div class="fav-item">
          <ProductCard :product="p" />
          <el-button size="small" type="danger" plain class="remove-btn" @click.stop="handleRemove(p.id)">
            取消收藏
          </el-button>
        </div>
      </el-col>
    </el-row>
    <el-empty v-if="!loading && products.length === 0" description="暂无收藏" />

    <div class="pagination" v-if="total > pageSize">
      <el-pagination :current-page="current" :page-size="pageSize" :total="total" layout="prev, pager, next" @current-change="handlePageChange" />
    </div>
  </div>
</template>

<style scoped>
.favorites h2 {
  margin-bottom: 20px;
}
.fav-item {
  position: relative;
  margin-bottom: 16px;
}
.remove-btn {
  position: absolute;
  top: 8px;
  right: 8px;
  z-index: 2;
}
.pagination {
  display: flex;
  justify-content: center;
  margin-top: 24px;
}
</style>
