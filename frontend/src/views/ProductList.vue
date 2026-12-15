<script setup lang="ts">
import { ref, reactive, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getProducts } from '@/api/product'
import { getCategories } from '@/api/category'
import type { Category, ProductListVO, ProductQuery, ProductStatus } from '@/api/types'
import ProductCard from '@/components/ProductCard.vue'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const products = ref<ProductListVO[]>([])
const total = ref(0)
const categories = ref<Category[]>([])

const query = reactive<ProductQuery>({
  keyword: '',
  categoryId: undefined,
  minPrice: undefined,
  maxPrice: undefined,
  condition: undefined,
  sortBy: 'created_at',
  sortOrder: 'desc',
  current: 1,
  size: 12,
})

const conditions = ['全新', '99新', '95新', '9成新', '8成新', '7成新及以下']

const sortOptions = [
  { label: '最新发布', value: 'created_at' },
  { label: '价格', value: 'price' },
  { label: '浏览量', value: 'view_count' },
]

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getProducts(query)
    products.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  query.current = 1
  fetchData()
}

const handlePageChange = (page: number) => {
  query.current = page
  fetchData()
}

const handleSortChange = (val: string) => {
  query.sortBy = val as ProductQuery['sortBy']
  query.current = 1
  fetchData()
}

const handleOrderChange = (val: string) => {
  query.sortOrder = val as 'asc' | 'desc'
  fetchData()
}

onMounted(async () => {
  const catId = route.query.categoryId
  if (catId) query.categoryId = Number(catId)
  const kw = route.query.keyword
  if (kw) query.keyword = String(kw)

  try {
    const res = await getCategories()
    categories.value = res.data
  } catch { /* ignore */ }
  fetchData()
})

watch(() => route.query, (q) => {
  if (q.categoryId) query.categoryId = Number(q.categoryId)
  if (q.keyword) query.keyword = String(q.keyword)
  query.current = 1
  fetchData()
})
</script>

<template>
  <div class="product-list">
    <div class="filter-bar">
      <el-input
        v-model="query.keyword"
        placeholder="搜索商品名称或描述..."
        clearable
        style="width: 240px"
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      />
      <el-select v-model="query.categoryId" placeholder="全部分类" clearable @change="handleSearch" style="width: 140px">
        <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
      </el-select>
      <el-select v-model="query.condition" placeholder="全部成色" clearable @change="handleSearch" style="width: 140px">
        <el-option v-for="c in conditions" :key="c" :label="c" :value="c" />
      </el-select>
      <el-input-number v-model="query.minPrice" :min="0" placeholder="最低价" controls-position="right" style="width: 120px" @change="handleSearch" />
      <span class="separator">-</span>
      <el-input-number v-model="query.maxPrice" :min="0" placeholder="最高价" controls-position="right" style="width: 120px" @change="handleSearch" />
      <el-button type="primary" @click="handleSearch">搜索</el-button>
    </div>

    <div class="sort-bar">
      <span class="result-count">共 {{ total }} 件商品</span>
      <div class="sort-options">
        <span>排序：</span>
        <el-radio-group :model-value="query.sortBy" size="small" @update:model-value="handleSortChange">
          <el-radio-button v-for="opt in sortOptions" :key="opt.value" :value="opt.value">{{ opt.label }}</el-radio-button>
        </el-radio-group>
        <el-radio-group :model-value="query.sortOrder" size="small" @update:model-value="handleOrderChange" style="margin-left: 8px">
          <el-radio-button value="desc">降序</el-radio-button>
          <el-radio-button value="asc">升序</el-radio-button>
        </el-radio-group>
      </div>
    </div>

    <el-row :gutter="16" v-loading="loading">
      <el-col v-for="p in products" :key="p.id" :xs="12" :sm="8" :md="6">
        <ProductCard :product="p" />
      </el-col>
    </el-row>
    <el-empty v-if="!loading && products.length === 0" description="没有找到商品" />

    <div class="pagination" v-if="total > query.size!">
      <el-pagination
        :current-page="query.current"
        :page-size="query.size"
        :total="total"
        layout="prev, pager, next"
        @current-change="handlePageChange"
      />
    </div>
  </div>
</template>

<style scoped>
.filter-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}
.separator {
  color: #909399;
}
.sort-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
  font-size: 14px;
}
.result-count {
  color: #909399;
}
.sort-options {
  display: flex;
  align-items: center;
  gap: 4px;
}
.pagination {
  display: flex;
  justify-content: center;
  margin-top: 24px;
}
</style>
