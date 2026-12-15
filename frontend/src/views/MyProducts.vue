<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getMyProducts, getProductDetail, offShelfProduct, deleteProduct } from '@/api/product'
import type { ProductListVO, ProductQuery, ProductStatus } from '@/api/types'

const loading = ref(false)
const products = ref<ProductListVO[]>([])
const total = ref(0)

const query = reactive<ProductQuery>({
  status: '',
  current: 1,
  size: 10,
})

const statusOptions: { label: string; value: ProductStatus | '' }[] = [
  { label: '全部', value: '' },
  { label: '在售', value: 'ON_SALE' },
  { label: '已预订', value: 'RESERVED' },
  { label: '已售出', value: 'SOLD' },
  { label: '已下架', value: 'OFF_SHELF' },
  { label: '审核中', value: 'PENDING' },
  { label: '已退回', value: 'REJECTED' },
  { label: '草稿', value: 'DRAFT' },
]

const statusLabel = (s: string) => {
  const map: Record<string, string> = {
    DRAFT: '草稿', PENDING: '审核中', ON_SALE: '在售', RESERVED: '已预订',
    SOLD: '已售出', OFF_SHELF: '已下架', REJECTED: '已退回',
  }
  return map[s] || s
}

const statusType = (s: string) => {
  const map: Record<string, string> = {
    ON_SALE: 'success', RESERVED: 'warning', SOLD: 'info',
    OFF_SHELF: 'info', PENDING: 'warning', DRAFT: '', REJECTED: 'danger',
  }
  return map[s] || ''
}

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getMyProducts(query)
    products.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

const handleOffShelf = async (id: number) => {
  await ElMessageBox.confirm('确定下架该商品？', '提示', { type: 'warning' })
  await offShelfProduct(id)
  ElMessage.success('已下架')
  fetchData()
}

const handleDelete = async (id: number) => {
  await ElMessageBox.confirm('确定删除？不可恢复', '警告', { type: 'warning' })
  await deleteProduct(id)
  ElMessage.success('已删除')
  fetchData()
}

const handlePageChange = (page: number) => {
  query.current = page
  fetchData()
}

/**
 * 退回理由与修改意见属于平台内部信息，列表 VO 刻意不返回，
 * 因此点开时再按商品详情拉一次（卖家本人可见）。
 */
const showReject = ref(false)
const rejectLoading = ref(false)
const rejectInfo = reactive({ title: '', reason: '', advice: '' })

const openRejectInfo = async (row: ProductListVO) => {
  rejectInfo.title = row.title
  rejectInfo.reason = ''
  rejectInfo.advice = ''
  showReject.value = true
  rejectLoading.value = true
  try {
    const res = await getProductDetail(row.id)
    rejectInfo.title = res.data.title
    rejectInfo.reason = res.data.rejectReason || ''
    rejectInfo.advice = res.data.rejectAdvice || ''
  } finally {
    rejectLoading.value = false
  }
}

onMounted(fetchData)
</script>

<template>
  <div class="my-products">
    <div class="page-header">
      <h2>我的商品</h2>
      <el-button type="primary" @click="$router.push('/products/publish')">发布新商品</el-button>
    </div>

    <div class="filter-bar">
      <el-radio-group v-model="query.status" @update:model-value="(v: any) => { query.status = v; query.current = 1; fetchData() }">
        <el-radio-button v-for="opt in statusOptions" :key="opt.value" :value="opt.value">
          {{ opt.label }}
        </el-radio-button>
      </el-radio-group>
    </div>

    <el-table :data="products" v-loading="loading" stripe>
      <el-table-column label="商品" min-width="200">
        <template #default="{ row }">
          <router-link :to="`/products/${row.id}`" class="product-link">{{ row.title }}</router-link>
        </template>
      </el-table-column>
      <el-table-column prop="price" label="价格" width="100">
        <template #default="{ row }">&yen;{{ row.price }}</template>
      </el-table-column>
      <el-table-column prop="condition" label="成色" width="100" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="viewCount" label="浏览" width="80" />
      <el-table-column prop="createdAt" label="发布时间" width="170" />
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="$router.push(`/products/edit/${row.id}`)">编辑</el-button>
          <el-button v-if="row.status === 'REJECTED'" link type="danger" @click="openRejectInfo(row)">退回原因</el-button>
          <el-button v-if="row.status === 'ON_SALE'" link type="warning" @click="handleOffShelf(row.id)">下架</el-button>
          <el-button link type="danger" @click="handleDelete(row.id)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination" v-if="total > query.size!">
      <el-pagination :current-page="query.current" :page-size="query.size" :total="total" layout="prev, pager, next" @current-change="handlePageChange" />
    </div>

    <el-dialog v-model="showReject" title="退回原因与修改意见" width="520px">
      <div v-loading="rejectLoading">
        <h4 class="reject-title">{{ rejectInfo.title }}</h4>
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="退回理由">{{ rejectInfo.reason || '（未填写）' }}</el-descriptions-item>
          <el-descriptions-item label="修改意见">{{ rejectInfo.advice || '（未填写）' }}</el-descriptions-item>
        </el-descriptions>
        <p class="reject-hint">按修改意见调整后保存，商品会重新进入审核队列。</p>
      </div>
      <template #footer>
        <el-button @click="showReject = false">知道了</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}
.filter-bar {
  margin-bottom: 16px;
}
.product-link {
  color: #409eff;
  text-decoration: none;
}
.product-link:hover {
  text-decoration: underline;
}
.pagination {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}
.reject-title {
  margin: 0 0 12px;
  font-size: 15px;
}
.reject-hint {
  margin: 12px 0 0;
  font-size: 13px;
  color: #909399;
}
</style>
