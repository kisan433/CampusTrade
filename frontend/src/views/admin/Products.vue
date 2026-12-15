<script setup lang="ts">
import { computed, ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { getAdminProducts, getAdminProductDetail, auditProduct } from '@/api/product'
import { reviewProductByAi } from '@/api/ai'
import type {
  AdminProductDetailVO,
  ProductListVO,
  ProductQuery,
  ProductReviewVO,
  ProductStatus,
} from '@/api/types'

const loading = ref(false)
const products = ref<ProductListVO[]>([])
const total = ref(0)

const query = reactive<ProductQuery>({
  keyword: '',
  status: 'PENDING',
  current: 1,
  size: 10,
})

const statusOptions: { label: string; value: ProductStatus | '' }[] = [
  { label: '待审核', value: 'PENDING' },
  { label: '全部', value: '' },
  { label: '在售', value: 'ON_SALE' },
  { label: '已拒绝', value: 'REJECTED' },
  { label: '已下架', value: 'OFF_SHELF' },
]

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getAdminProducts(query)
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

const showDetail = ref(false)
const detailLoading = ref(false)
const detail = ref<AdminProductDetailVO | null>(null)

const viewDetail = async (id: number) => {
  showDetail.value = true
  detail.value = null
  aiReview.value = null
  detailLoading.value = true
  try {
    const res = await getAdminProductDetail(id)
    detail.value = res.data
  } finally {
    detailLoading.value = false
  }
}

/** 管理端 AI 预审（可选动作）：只在管理员主动点击时调用，避免每次开弹窗都花一次调用 */
const aiReviewLoading = ref(false)
const aiReview = ref<ProductReviewVO | null>(null)

const handleAiReview = async () => {
  if (!detail.value || aiReviewLoading.value) return
  aiReviewLoading.value = true
  try {
    const res = await reviewProductByAi(detail.value.id)
    aiReview.value = res.data
  } catch {
    /* 失败提示由拦截器处理，管理员继续人工审核即可 */
  } finally {
    aiReviewLoading.value = false
  }
}

const reviewAlertType = (level: string) =>
  ({ HIGH: 'error', MEDIUM: 'warning', LOW: 'success' })[level] || 'info'

const riskTagType = (level: string) =>
  ({ HIGH: 'danger', MEDIUM: 'warning', INFO: 'info' })[level] || 'info'

/**
 * 审核提示：把"不该放行"的信号集中列出来，
 * 管理员不用逐条比对也能一眼看到风险点。
 */
const riskFlags = computed(() => {
  const data = detail.value
  if (!data) {
    return []
  }
  const flags: string[] = []
  if (data.sellerAccount && data.sellerAccount.status !== 1) {
    flags.push('卖家账号已被禁用')
  }
  if (data.categoryStatus === 0) {
    flags.push('商品分类已停用')
  }
  if (data.campusStatus === 0) {
    flags.push('所选校园交易点已停用')
  }
  if (data.pendingReportCount > 0) {
    flags.push(`该商品有 ${data.pendingReportCount} 条待处理举报`)
  }
  if (!data.images?.length) {
    flags.push('卖家未上传图片')
  }
  if (!data.description) {
    flags.push('卖家未填写商品描述')
  }
  return flags
})

const handleApprove = async (id: number) => {
  await auditProduct(id, { approved: true })
  ElMessage.success('已通过')
  closeAndRefresh()
}

/**
 * 退回必须同时给出理由与修改意见（后端也会拦），
 * 因此用独立表单弹窗而不是一个输入框的 prompt。
 */
const showReject = ref(false)
const rejectFormRef = ref<FormInstance>()
const rejectForm = reactive({ id: 0, title: '', reason: '', advice: '' })
const rejectRules: FormRules = {
  reason: [{ required: true, message: '请填写退回理由', trigger: 'blur' }],
  advice: [{ required: true, message: '请填写修改意见', trigger: 'blur' }],
}

const openReject = (id: number, title?: string) => {
  rejectForm.id = id
  rejectForm.title = title || `商品 #${id}`
  rejectForm.reason = ''
  rejectForm.advice = ''
  showReject.value = true
  rejectFormRef.value?.clearValidate()
}

const submitReject = async () => {
  if (!rejectFormRef.value) return
  const valid = await rejectFormRef.value.validate().catch(() => false)
  if (!valid) return
  await auditProduct(rejectForm.id, {
    approved: false,
    rejectReason: rejectForm.reason.trim(),
    rejectAdvice: rejectForm.advice.trim(),
  })
  ElMessage.success('已退回，理由与修改意见已留给卖家')
  showReject.value = false
  closeAndRefresh()
}

const closeAndRefresh = () => {
  showDetail.value = false
  detail.value = null
  fetchData()
}

const statusType = (s: string) => {
  const map: Record<string, string> = {
    ON_SALE: 'success',
    PENDING: 'warning',
    RESERVED: 'warning',
    REJECTED: 'danger',
    OFF_SHELF: 'info',
    SOLD: 'info',
    DRAFT: 'info',
  }
  return map[s] || ''
}

const statusLabel = (s: string) => {
  const map: Record<string, string> = {
    DRAFT: '草稿',
    PENDING: '待审核',
    ON_SALE: '在售',
    RESERVED: '已预约',
    SOLD: '已售出',
    OFF_SHELF: '已下架',
    REJECTED: '已拒绝',
  }
  return map[s] || s
}

const reportStatusLabel = (s: string) => {
  const map: Record<string, string> = {
    PENDING: '待处理',
    PROCESSING: '处理中',
    RESOLVED: '已成立',
    REJECTED: '已驳回',
  }
  return map[s] || s
}

const reportStatusType = (s: string) => {
  const map: Record<string, string> = {
    PENDING: 'warning',
    PROCESSING: 'primary',
    RESOLVED: 'success',
    REJECTED: 'info',
  }
  return map[s] || ''
}

onMounted(fetchData)
</script>

<template>
  <div class="admin-products">
    <h2>商品审核</h2>

    <div class="filter-bar">
      <el-radio-group
        v-model="query.status"
        @update:model-value="(v: any) => { query.status = v; handleSearch() }"
      >
        <el-radio-button v-for="opt in statusOptions" :key="opt.value" :value="opt.value">
          {{ opt.label }}
        </el-radio-button>
      </el-radio-group>
      <el-input
        v-model="query.keyword"
        placeholder="搜索商品名称"
        clearable
        style="width: 200px"
        @keyup.enter="handleSearch"
      />
      <el-button type="primary" @click="handleSearch">查询</el-button>
    </div>

    <el-table :data="products" v-loading="loading" stripe>
      <el-table-column label="封面" width="76">
        <template #default="{ row }">
          <el-image
            v-if="row.coverImage"
            :src="row.coverImage"
            fit="cover"
            class="thumb"
            :preview-src-list="[row.coverImage]"
            preview-teleported
          />
          <span v-else class="muted">无图</span>
        </template>
      </el-table-column>
      <el-table-column prop="title" label="商品名称" min-width="180" show-overflow-tooltip />
      <el-table-column label="分类" width="110">
        <template #default="{ row }">{{ row.categoryName || '-' }}</template>
      </el-table-column>
      <el-table-column prop="price" label="价格" width="90">
        <template #default="{ row }">&yen;{{ row.price }}</template>
      </el-table-column>
      <el-table-column prop="sellerNickname" label="卖家" width="110" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="viewCount" label="浏览" width="70" />
      <el-table-column prop="createdAt" label="发布时间" width="170" />
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="viewDetail(row.id)">查看</el-button>
          <el-button v-if="row.status === 'PENDING'" link type="success" @click="handleApprove(row.id)">通过</el-button>
          <el-button v-if="row.status === 'PENDING'" link type="danger" @click="openReject(row.id, row.title)">退回</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination" v-if="total > (query.size || 10)">
      <el-pagination
        :current-page="query.current"
        :page-size="query.size"
        :total="total"
        layout="prev, pager, next"
        @current-change="handlePageChange"
      />
    </div>

    <el-dialog v-model="showDetail" title="商品审核详情" width="880px" top="4vh">
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <el-alert
            v-if="riskFlags.length"
            type="warning"
            :closable="false"
            class="risk-alert"
            :title="`审核提示：${riskFlags.join('；')}`"
          />

          <div class="detail-head">
            <h3 class="detail-title">{{ detail.title }}</h3>
            <div class="head-meta">
              <el-tag size="small" :type="statusType(detail.status)">{{ statusLabel(detail.status) }}</el-tag>
              <el-tag size="small" type="info">{{ detail.condition }}</el-tag>
              <el-tag v-if="detail.negotiable" size="small" type="info">可议价</el-tag>
              <span class="price">&yen;{{ detail.price }}</span>
            </div>
          </div>

          <section class="block">
            <h4>商品图片（{{ detail.images?.length || 0 }} 张）</h4>
            <div v-if="detail.images?.length" class="gallery">
              <el-image
                v-for="(img, idx) in detail.images"
                :key="idx"
                :src="img"
                fit="cover"
                class="gallery-item"
                :preview-src-list="detail.images"
                :initial-index="idx"
                preview-teleported
              />
            </div>
            <p v-else class="empty">卖家未上传图片，无法核对实物</p>
          </section>

          <section class="block">
            <h4>商品属性</h4>
            <el-descriptions :column="2" border size="small">
              <el-descriptions-item label="商品 ID">{{ detail.id }}</el-descriptions-item>
              <el-descriptions-item label="分类">
                {{ detail.categoryName || '未选择分类' }}
                <el-tag v-if="detail.categoryStatus === 0" size="small" type="danger">分类已停用</el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="价格">&yen;{{ detail.price }}</el-descriptions-item>
              <el-descriptions-item label="成色">{{ detail.condition }}</el-descriptions-item>
              <el-descriptions-item label="使用时长">{{ detail.usageDuration || '-' }}</el-descriptions-item>
              <el-descriptions-item label="是否可议价">{{ detail.negotiable ? '可议价' : '不议价' }}</el-descriptions-item>
              <el-descriptions-item label="原包装">{{ detail.originalPackage ? '有' : '无' }}</el-descriptions-item>
              <el-descriptions-item label="卖家填写的交易地点">{{ detail.locationText || '-' }}</el-descriptions-item>
              <el-descriptions-item label="校园交易点">
                {{ detail.campusName || '未指定' }}
                <el-tag v-if="detail.campusStatus === 0" size="small" type="danger">交易点已停用</el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="发布时间">{{ detail.createdAt }}</el-descriptions-item>
              <el-descriptions-item label="最后修改">{{ detail.updatedAt || '-' }}</el-descriptions-item>
              <el-descriptions-item label="浏览量">{{ detail.viewCount }}</el-descriptions-item>
            </el-descriptions>
          </section>

          <section class="block">
            <h4>商品文案</h4>
            <div class="text-item">
              <span class="text-label">商品描述</span>
              <p :class="{ empty: !detail.description }">{{ detail.description || '卖家未填写' }}</p>
            </div>
            <div class="text-item">
              <span class="text-label">瑕疵说明</span>
              <p :class="{ empty: !detail.defectDescription }">{{ detail.defectDescription || '卖家未填写' }}</p>
            </div>
            <div class="text-item">
              <span class="text-label">配件情况</span>
              <p :class="{ empty: !detail.accessoryDescription }">{{ detail.accessoryDescription || '卖家未填写' }}</p>
            </div>
          </section>

          <section class="block">
            <h4>卖家信息</h4>
            <div class="seller-row">
              <el-avatar :size="44" :src="detail.seller?.avatar || undefined">
                {{ detail.sellerAccount?.nickname?.charAt(0) || '?' }}
              </el-avatar>
              <div class="seller-name">
                <strong>{{ detail.sellerAccount?.nickname || detail.seller?.nickname || '未知卖家' }}</strong>
                <el-tag
                  size="small"
                  :type="detail.sellerAccount?.status === 1 ? 'success' : 'danger'"
                  class="seller-status"
                >
                  {{ detail.sellerAccount?.status === 1 ? '账号正常' : '账号已禁用' }}
                </el-tag>
              </div>
            </div>
            <el-descriptions :column="2" border size="small">
              <el-descriptions-item label="登录账号">{{ detail.sellerAccount?.username || '-' }}</el-descriptions-item>
              <el-descriptions-item label="手机号">{{ detail.sellerAccount?.phone || '-' }}</el-descriptions-item>
              <el-descriptions-item label="注册时间">{{ detail.sellerAccount?.createdAt || '-' }}</el-descriptions-item>
              <el-descriptions-item label="信用评分">
                {{ detail.seller?.avgScore ?? 0 }} 分（{{ detail.seller?.ratingCount ?? 0 }} 条评价）
              </el-descriptions-item>
              <el-descriptions-item label="好评率">{{ detail.seller?.goodRate ?? 0 }}%</el-descriptions-item>
              <el-descriptions-item label="已完成交易">{{ detail.seller?.completedTrades ?? 0 }} 笔</el-descriptions-item>
              <el-descriptions-item label="该卖家商品" :span="2">
                在售 {{ detail.sellerOnSaleCount }} 件 / 待审核 {{ detail.sellerPendingCount }} 件 /
                被拒 {{ detail.sellerRejectedCount }} 件
              </el-descriptions-item>
            </el-descriptions>
          </section>

          <section class="block">
            <h4>审核参考</h4>
            <el-descriptions :column="2" border size="small">
              <el-descriptions-item label="本商品交易记录">{{ detail.productTradeCount }} 笔</el-descriptions-item>
              <el-descriptions-item label="举报情况">
                累计 {{ detail.reportCount }} 条
                <el-tag v-if="detail.pendingReportCount > 0" size="small" type="danger">
                  待处理 {{ detail.pendingReportCount }} 条
                </el-tag>
              </el-descriptions-item>
            </el-descriptions>
            <el-table v-if="detail.reports?.length" :data="detail.reports" size="small" max-height="200" class="report-table">
              <el-table-column prop="reporterNickname" label="举报人" width="100" />
              <el-table-column prop="reason" label="举报原因" min-width="130" show-overflow-tooltip />
              <el-table-column prop="description" label="补充说明" min-width="150" show-overflow-tooltip>
                <template #default="{ row }">{{ row.description || '-' }}</template>
              </el-table-column>
              <el-table-column label="状态" width="90">
                <template #default="{ row }">
                  <el-tag size="small" :type="reportStatusType(row.status)">{{ reportStatusLabel(row.status) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="createdAt" label="提交时间" width="165" />
            </el-table>

            <div class="ai-review">
              <div class="ai-review-head">
                <el-button size="small" :loading="aiReviewLoading" @click="handleAiReview">AI 预审</el-button>
                <span class="ai-tip">让 AI 先看一遍文案，结论仅供参考，是否放行由你决定</span>
              </div>
              <template v-if="aiReview">
                <el-alert
                  :type="reviewAlertType(aiReview.riskLevel)"
                  :closable="false"
                  class="ai-review-summary"
                  :title="aiReview.summary ? `预审结论：${aiReview.summary}` : '预审结论：未给出总结'"
                />
                <div v-if="aiReview.points.length" class="ai-review-list">
                  <div v-for="(point, index) in aiReview.points" :key="index" class="ai-review-item">
                    <el-tag size="small" :type="riskTagType(point.level)">{{ point.title }}</el-tag>
                    <span>{{ point.detail }}</span>
                  </div>
                </div>
                <p v-else class="ai-tip">未发现需要特别核实的点。</p>
              </template>
            </div>
          </section>

          <el-alert
            v-if="detail.rejectReason || detail.rejectAdvice"
            type="error"
            :closable="false"
            class="reject-alert"
            title="上次退回记录"
          >
            <p>退回理由：{{ detail.rejectReason || '（旧记录未填写）' }}</p>
            <p>修改意见：{{ detail.rejectAdvice || '（旧记录未填写）' }}</p>
          </el-alert>
        </template>
      </div>

      <template #footer>
        <el-button @click="closeAndRefresh">关闭</el-button>
        <template v-if="detail && detail.status === 'PENDING'">
          <el-button type="danger" @click="openReject(detail.id, detail.title)">退回商品</el-button>
          <el-button type="primary" @click="handleApprove(detail.id)">审核通过</el-button>
        </template>
      </template>
    </el-dialog>

    <el-dialog v-model="showReject" title="退回商品" width="560px">
      <el-alert
        type="info"
        :closable="false"
        class="reject-tip"
        :title="`商品：${rejectForm.title}`"
        description="退回理由与修改意见会展示给卖家，请写清具体问题与整改方向，两项均为必填。"
      />
      <el-form
        ref="rejectFormRef"
        :model="rejectForm"
        :rules="rejectRules"
        label-width="90px"
        class="reject-form"
      >
        <el-form-item label="退回理由" prop="reason">
          <el-input
            v-model="rejectForm.reason"
            type="textarea"
            :rows="3"
            maxlength="255"
            show-word-limit
            placeholder="例如：商品图片与描述不符，无法核实实物成色"
          />
        </el-form-item>
        <el-form-item label="修改意见" prop="advice">
          <el-input
            v-model="rejectForm.advice"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="例如：请补充实拍图，并在描述中注明使用时长与瑕疵后重新提交"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showReject = false">取消</el-button>
        <el-button type="danger" @click="submitReject">确认退回</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.admin-products h2 {
  margin-bottom: 20px;
}
.filter-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}
.pagination {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}
.muted {
  color: #c0c4cc;
}
.thumb {
  width: 52px;
  height: 52px;
  border-radius: 4px;
  display: block;
}
.detail-body {
  min-height: 200px;
  max-height: 68vh;
  overflow-y: auto;
  padding-right: 6px;
}
.risk-alert {
  margin-bottom: 16px;
}
.detail-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 4px;
}
.detail-title {
  font-size: 18px;
  margin: 0;
}
.head-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}
.head-meta .price {
  font-size: 22px;
  font-weight: 700;
  color: #f56c6c;
}
.block {
  margin-top: 20px;
}
.block h4 {
  margin: 0 0 10px;
  font-size: 15px;
  color: #303133;
  border-left: 3px solid #409eff;
  padding-left: 8px;
}
.gallery {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.gallery-item {
  width: 110px;
  height: 110px;
  border-radius: 4px;
  cursor: zoom-in;
}
.text-item {
  margin-bottom: 12px;
  font-size: 14px;
}
.text-item .text-label {
  display: block;
  color: #909399;
  margin-bottom: 4px;
}
.text-item p {
  margin: 0;
  color: #606266;
  line-height: 1.6;
  white-space: pre-wrap;
}
.empty {
  color: #c0c4cc;
  font-size: 13px;
}
.seller-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}
.seller-name {
  display: flex;
  align-items: center;
  gap: 8px;
}
.report-table {
  margin-top: 12px;
}
.ai-review {
  margin-top: 16px;
  border-top: 1px dashed #ebeef5;
  padding-top: 12px;
}
.ai-review-head {
  display: flex;
  align-items: center;
  gap: 10px;
}
.ai-review-summary {
  margin-top: 12px;
}
.ai-review-list {
  margin-top: 8px;
}
.ai-review-item {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 8px 0;
  font-size: 13px;
  line-height: 1.7;
  color: #606266;
  border-bottom: 1px solid #f5f7fa;
}
.ai-review-item:last-child {
  border-bottom: none;
}
.ai-review-item :deep(.el-tag) {
  flex-shrink: 0;
}
.reject-alert {
  margin-top: 20px;
}
.reject-alert p {
  margin: 4px 0 0;
  line-height: 1.6;
}
.reject-tip {
  margin-bottom: 16px;
}
.reject-form {
  margin-top: 4px;
}
</style>
