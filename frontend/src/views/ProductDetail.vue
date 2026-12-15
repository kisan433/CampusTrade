<script setup lang="ts">
import { computed, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getProductDetail, deleteProduct, offShelfProduct } from '@/api/product'
import { addFavorite, removeFavorite } from '@/api/favorite'
import { createTrade } from '@/api/trade'
import { createReport } from '@/api/report'
import { getPriceReference } from '@/api/ai'
import { getLocations } from '@/api/category'
import { useUserStore } from '@/stores/user'
import type { ProductDetailVO, CampusTradeLocation, PriceReferenceVO } from '@/api/types'
import SellerRatingCard from '@/components/SellerRatingCard.vue'
import PriceReferenceDialog from '@/components/PriceReferenceDialog.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

/** 未登录时详情页只做浏览：发起交易、收藏、举报都需要登录 */
const loggedIn = computed(() => userStore.isLoggedIn())

const loading = ref(true)
const product = ref<ProductDetailVO | null>(null)
const currentImage = ref(0)
const locations = ref<CampusTradeLocation[]>([])

/** AI 价格参考（SRS 21.4）：买家侧判断"值不值"，只给参考不改任何数据 */
const priceVisible = ref(false)
const priceLoading = ref(false)
const priceResult = ref<PriceReferenceVO | null>(null)

const handlePriceReference = async () => {
  if (!product.value || priceLoading.value) return
  // 价格参考接口需要登录：未登录时直接引导，避免先撞 401 再被弹回首页（那条路径不带回跳地址）
  if (!loggedIn.value) {
    goLogin()
    return
  }
  priceLoading.value = true
  try {
    const res = await getPriceReference({ productId: product.value.id })
    priceResult.value = res.data
    priceVisible.value = true
  } catch {
    /* 失败提示由拦截器处理 */
  } finally {
    priceLoading.value = false
  }
}

const showTradeDialog = ref(false)
const tradeForm = ref({
  price: 0,
  tradeDate: '',
  tradeTimeStart: '',
  campusLocationId: null as number | null,
  message: '',
})

const fetchProduct = async () => {
  loading.value = true
  try {
    const id = Number(route.params.id)
    const res = await getProductDetail(id)
    product.value = res.data
    if (res.data.images?.length) currentImage.value = 0
  } finally {
    loading.value = false
  }
}

const handleFavorite = async () => {
  if (!product.value) return
  if (product.value.favorited) {
    await removeFavorite(product.value.id)
    product.value.favorited = false
    ElMessage.success('已取消收藏')
  } else {
    await addFavorite(product.value.id)
    product.value.favorited = true
    ElMessage.success('已收藏')
  }
}

const handleTrade = () => {
  if (!product.value) return
  tradeForm.value.price = product.value.price
  showTradeDialog.value = true
}

/** 引导登录并带回跳地址，登录后回到当前商品，避免用户填完表单才被 401 弹回 */
const goLogin = () => {
  router.push({ name: 'Login', query: { redirect: route.fullPath } })
}

const submitTrade = async () => {
  if (!product.value) return
  if (!tradeForm.value.tradeDate || !tradeForm.value.tradeTimeStart) {
    ElMessage.warning('请填写交易日期和时间')
    return
  }
  try {
    const res = await createTrade({
      productId: product.value.id,
      proposal: {
        price: tradeForm.value.price,
        tradeDate: tradeForm.value.tradeDate,
        tradeTimeStart: tradeForm.value.tradeTimeStart,
        campusLocationId: tradeForm.value.campusLocationId ?? undefined,
        message: tradeForm.value.message || undefined,
      },
    })
    ElMessage.success('交易已发起')
    router.push(`/trades/${res.data}`)
  } catch { /* handled by interceptor */ }
}

const handleOffShelf = async () => {
  if (!product.value) return
  await ElMessageBox.confirm('确定下架该商品？', '提示', { type: 'warning' })
  await offShelfProduct(product.value.id)
  ElMessage.success('已下架')
  fetchProduct()
}

const handleDelete = async () => {
  if (!product.value) return
  await ElMessageBox.confirm('确定删除该商品？此操作不可恢复', '警告', { type: 'warning' })
  await deleteProduct(product.value.id)
  ElMessage.success('已删除')
  router.push('/my-products')
}

const handleReport = async () => {
  if (!product.value) return
  const { value } = await ElMessageBox.prompt('请输入举报原因', '举报商品', {
    confirmButtonText: '提交',
    cancelButtonText: '取消',
    inputPattern: /.+/,
    inputErrorMessage: '请输入举报原因',
  })
  await createReport({
    reportType: 'PRODUCT',
    productId: product.value.id,
    reason: 'PRODUCT',
    description: value,
  })
  ElMessage.success('举报已提交')
}

onMounted(() => {
  fetchProduct()
  getLocations()
    .then((res) => { locations.value = res.data })
    .catch(() => { /* 地点拉取失败不阻断页面 */ })
})
</script>

<template>
  <div class="product-detail" v-loading="loading">
    <template v-if="product">
      <div class="detail-layout">
        <div class="gallery">
          <div class="main-image">
            <img v-if="product.images?.length" :src="product.images[currentImage]" :alt="product.title" />
            <div v-else class="no-image">
              <el-icon :size="60"><Picture /></el-icon>
              <p>暂无图片</p>
            </div>
          </div>
          <div class="thumbnails" v-if="product.images?.length > 1">
            <img
              v-for="(img, idx) in product.images"
              :key="idx"
              :src="img"
              :class="{ active: idx === currentImage }"
              @click="currentImage = idx"
            />
          </div>
        </div>

        <div class="info">
          <h1 class="title">{{ product.title }}</h1>
          <div class="price-row">
            <span class="price">&yen;{{ product.price }}</span>
            <el-tag v-if="product.negotiable" type="info" size="small">可议价</el-tag>
            <el-tag>{{ product.condition }}</el-tag>
            <el-tag :type="product.status === 'ON_SALE' ? 'success' : 'info'" size="small">{{ product.status }}</el-tag>
            <el-button size="small" :loading="priceLoading" @click="handlePriceReference">
              AI 估价参考
            </el-button>
          </div>

          <div class="detail-fields">
            <div class="field" v-if="product.categoryName">
              <span class="label">分类</span>
              <span>{{ product.categoryName }}</span>
            </div>
            <div class="field" v-if="product.usageDuration">
              <span class="label">使用时长</span>
              <span>{{ product.usageDuration }}</span>
            </div>
            <div class="field" v-if="product.locationText">
              <span class="label">交易地点</span>
              <span>{{ product.locationText }}</span>
            </div>
            <div class="field">
              <span class="label">发布时间</span>
              <span>{{ product.createdAt }}</span>
            </div>
            <div class="field">
              <span class="label">浏览次数</span>
              <span>{{ product.viewCount }}</span>
            </div>
          </div>

          <div class="description" v-if="product.description">
            <h3>商品描述</h3>
            <p>{{ product.description }}</p>
          </div>
          <div class="description" v-if="product.defectDescription">
            <h3>瑕疵说明</h3>
            <p>{{ product.defectDescription }}</p>
          </div>
          <div class="description" v-if="product.accessoryDescription">
            <h3>配件说明</h3>
            <p>{{ product.accessoryDescription }}</p>
          </div>

          <div class="actions">
            <template v-if="product.status === 'ON_SALE' && !product.ownedByCurrentUser && loggedIn">
              <el-button type="primary" size="large" @click="handleTrade">发起交易</el-button>
              <el-button size="large" @click="handleFavorite">
                {{ product.favorited ? '取消收藏' : '收藏' }}
              </el-button>
              <el-button size="small" type="danger" plain @click="handleReport">举报</el-button>
            </template>
            <!-- 游客：直接引导登录，不在前端假装可以操作（后端本来也会拦） -->
            <template v-else-if="product.status === 'ON_SALE' && !product.ownedByCurrentUser">
              <el-button type="primary" size="large" @click="goLogin">登录后即可发起交易</el-button>
              <span class="login-hint">收藏与举报同样需要先登录</span>
            </template>
            <template v-if="product.ownedByCurrentUser">
              <el-button type="primary" @click="router.push(`/products/edit/${product.id}`)">编辑</el-button>
              <el-button v-if="product.status === 'ON_SALE'" type="warning" @click="handleOffShelf">下架</el-button>
              <el-button type="danger" @click="handleDelete">删除</el-button>
            </template>
          </div>
        </div>
      </div>

      <div class="seller-section">
        <h3>卖家信息</h3>
        <SellerRatingCard :seller="product.seller" />
      </div>

      <el-dialog v-model="showTradeDialog" title="发起交易" width="480px">
        <el-form label-width="80px">
          <el-form-item label="出价">
            <el-input-number v-model="tradeForm.price" :min="0" :precision="2" style="width: 100%" />
          </el-form-item>
          <el-form-item label="交易日期">
            <el-date-picker v-model="tradeForm.tradeDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
          <el-form-item label="开始时间">
            <el-time-picker v-model="tradeForm.tradeTimeStart" format="HH:mm" value-format="HH:mm:ss" style="width: 100%" />
          </el-form-item>
          <el-form-item label="交易地点">
            <el-select v-model="tradeForm.campusLocationId" placeholder="选择校园交易点" clearable style="width: 100%">
              <el-option
                v-for="loc in locations"
                :key="loc.id"
                :label="loc.area ? `${loc.campus} · ${loc.name}（${loc.area}）` : `${loc.campus} · ${loc.name}`"
                :value="loc.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="留言">
            <el-input v-model="tradeForm.message" type="textarea" :rows="3" placeholder="给卖家说点什么..." />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showTradeDialog = false">取消</el-button>
          <el-button type="primary" @click="submitTrade">提交</el-button>
        </template>
      </el-dialog>

      <PriceReferenceDialog v-model="priceVisible" :result="priceResult" />
    </template>
  </div>
</template>

<style scoped>
.detail-layout {
  display: flex;
  gap: 32px;
  margin-bottom: 32px;
}
.gallery {
  width: 420px;
  flex-shrink: 0;
}
.main-image {
  aspect-ratio: 1;
  border-radius: 8px;
  overflow: hidden;
  background: #f5f7fa;
  margin-bottom: 12px;
}
.main-image img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.no-image {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #c0c4cc;
}
.thumbnails {
  display: flex;
  gap: 8px;
}
.thumbnails img {
  width: 60px;
  height: 60px;
  object-fit: cover;
  border-radius: 4px;
  cursor: pointer;
  border: 2px solid transparent;
}
.thumbnails img.active {
  border-color: #409eff;
}
.info {
  flex: 1;
  min-width: 0;
}
.title {
  font-size: 22px;
  margin-bottom: 12px;
}
.price-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 20px;
}
.price {
  font-size: 28px;
  font-weight: 700;
  color: #f56c6c;
}
.detail-fields {
  margin-bottom: 20px;
}
.field {
  display: flex;
  padding: 6px 0;
  font-size: 14px;
  border-bottom: 1px solid #f5f7fa;
}
.field .label {
  width: 80px;
  color: #909399;
  flex-shrink: 0;
}
.description {
  margin-bottom: 16px;
}
.description h3 {
  font-size: 15px;
  margin-bottom: 6px;
  color: #303133;
}
.description p {
  font-size: 14px;
  color: #606266;
  line-height: 1.6;
}
.actions {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 24px;
}
.login-hint {
  font-size: 12px;
  color: #909399;
}
.seller-section {
  margin-top: 24px;
}
.seller-section h3 {
  margin-bottom: 12px;
}
@media (max-width: 768px) {
  .detail-layout {
    flex-direction: column;
  }
  .gallery {
    width: 100%;
  }
}
</style>
