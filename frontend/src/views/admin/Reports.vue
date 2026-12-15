<script setup lang="ts">
import { computed, reactive, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminReportDetail, getAdminReports, handleAdminReport } from '@/api/admin'
import type {
  AdminReportQuery,
  AdminReportVO,
  ReportHandleAction,
  ReportType,
} from '@/api/types'

const loading = ref(false)
const reports = ref<AdminReportVO[]>([])
const total = ref(0)

const query = reactive<AdminReportQuery>({
  status: 'PENDING',
  reportType: '',
  current: 1,
  size: 10,
})

const statusOptions = [
  { label: '待处理', value: 'PENDING' },
  { label: '全部', value: '' },
  { label: '已成立', value: 'RESOLVED' },
  { label: '已驳回', value: 'REJECTED' },
]

const typeOptions = [
  { label: '全部类型', value: '' },
  { label: '商品举报', value: 'PRODUCT' },
  { label: '评价举报', value: 'RATING' },
  { label: '交易举报', value: 'TRADE' },
]

/** 处置动作必须与举报类型匹配，否则后端会拒绝要求重新选择 */
const actionOptions: Record<ReportType, { label: string; value: ReportHandleAction }[]> = {
  PRODUCT: [
    { label: '仅记录举报成立', value: 'NONE' },
    { label: '下架被举报商品', value: 'OFF_SHELF_PRODUCT' },
    { label: '禁用被举报卖家', value: 'DISABLE_USER' },
  ],
  TRADE: [
    { label: '仅记录举报成立', value: 'NONE' },
    { label: '关闭被举报交易', value: 'CANCEL_TRADE' },
    { label: '禁用被举报方账号', value: 'DISABLE_USER' },
  ],
  RATING: [
    { label: '仅记录举报成立', value: 'NONE' },
    { label: '标记评价违规', value: 'MARK_RATING_VIOLATION' },
    { label: '禁用被举报评价人', value: 'DISABLE_USER' },
  ],
}

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getAdminReports(query)
    reports.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  query.current = 1
  fetchData()
}

const showHandle = ref(false)
const showDetail = ref(false)
const current = ref<AdminReportVO | null>(null)
const detail = ref<AdminReportVO | null>(null)
const form = reactive<{ upheld: boolean; action: ReportHandleAction; handleResult: string }>({
  upheld: true,
  action: 'NONE',
  handleResult: '',
})

const availableActions = computed(() =>
  current.value ? actionOptions[current.value.reportType] : [],
)

const openHandle = (row: AdminReportVO) => {
  current.value = row
  form.upheld = true
  form.action = 'NONE'
  form.handleResult = ''
  showHandle.value = true
}

const openDetail = async (row: AdminReportVO) => {
  const res = await getAdminReportDetail(row.id)
  detail.value = res.data
  showDetail.value = true
}

const submitHandle = async () => {
  if (!current.value) {
    return
  }
  await handleAdminReport(current.value.id, {
    upheld: form.upheld,
    // 驳回时不允许带处置动作，后端会拦截，这里直接不传
    action: form.upheld ? form.action : 'NONE',
    handleResult: form.handleResult.trim() || undefined,
  })
  ElMessage.success(form.upheld ? '举报已成立并完成处置' : '举报已驳回')
  showHandle.value = false
  fetchData()
}

const handlePageChange = (page: number) => {
  query.current = page
  fetchData()
}

const typeLabel = (type: ReportType) =>
  ({ PRODUCT: '商品', RATING: '评价', TRADE: '交易' })[type]

const typeTag = (type: ReportType) =>
  ({ PRODUCT: 'primary', RATING: 'warning', TRADE: 'success' })[type]

const statusLabel = (status: string) =>
  ({ PENDING: '待处理', PROCESSING: '处理中', RESOLVED: '已成立', REJECTED: '已驳回' })[status] ||
  status

const statusTag = (status: string) =>
  ({ PENDING: 'warning', PROCESSING: 'primary', RESOLVED: 'success', REJECTED: 'info' })[status] || ''

/** 举报目标摘要：商品看标题、交易看单号、评价看评价 ID */
const targetText = (row: AdminReportVO) => {
  if (row.reportType === 'PRODUCT') {
    return row.productTitle || `商品 #${row.productId}`
  }
  if (row.reportType === 'TRADE') {
    return row.tradeNo || `交易 #${row.tradeId}`
  }
  return `评价 #${row.ratingId}`
}

onMounted(fetchData)
</script>

<template>
  <div class="admin-reports">
    <h2>举报管理</h2>

    <div class="filter-bar">
      <el-radio-group v-model="query.status" @update:model-value="handleSearch">
        <el-radio-button v-for="opt in statusOptions" :key="opt.value" :value="opt.value">
          {{ opt.label }}
        </el-radio-button>
      </el-radio-group>
      <el-select v-model="query.reportType" style="width: 140px" @change="handleSearch">
        <el-option v-for="opt in typeOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
      </el-select>
    </div>

    <el-table :data="reports" v-loading="loading" stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column label="类型" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="typeTag(row.reportType)">{{ typeLabel(row.reportType) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="被举报对象" min-width="170">
        <template #default="{ row }">{{ targetText(row) }}</template>
      </el-table-column>
      <el-table-column prop="reporterNickname" label="举报人" width="110" />
      <el-table-column prop="reason" label="举报原因" min-width="160" show-overflow-tooltip />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="statusTag(row.status)">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="提交时间" width="170" />
      <!-- 被举报人的历史被举报次数：列表里就能看出谁是"常客"，不必逐个点开 -->
      <el-table-column label="被举报人" width="150">
        <template #default="{ row }">
          <span>{{ row.targetNickname || '-' }}</span>
          <el-tag
            v-if="(row.targetReportedCount || 0) > 1"
            size="small"
            type="danger"
            class="repeat-tag"
          >
            {{ row.targetReportedCount }} 次
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">查看</el-button>
          <el-button v-if="row.status === 'PENDING'" link type="success" @click="openHandle(row)">
            处理
          </el-button>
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

    <el-dialog v-model="showDetail" title="举报详情" width="560px">
      <template v-if="detail">
        <el-descriptions :column="1" border>
          <el-descriptions-item label="举报类型">{{ typeLabel(detail.reportType) }}</el-descriptions-item>
          <el-descriptions-item label="被举报对象">{{ targetText(detail) }}</el-descriptions-item>
          <el-descriptions-item label="举报人">{{ detail.reporterNickname }}</el-descriptions-item>
          <!--
            被举报人与其历史被举报次数：识别惯犯的关键信号。
            单次举报证明不了什么，"同一个人反复被举报"才是有用的模式证据。
          -->
          <el-descriptions-item v-if="detail.targetUserId" label="被举报人">
            {{ detail.targetNickname || `用户 ${detail.targetUserId}` }}
            <el-tag
              v-if="(detail.targetReportedCount || 0) > 1"
              size="small"
              type="danger"
              class="repeat-tag"
            >
              累计被举报 {{ detail.targetReportedCount }} 次
            </el-tag>
            <el-tag v-else size="small" type="info" class="repeat-tag">首次被举报</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="举报原因">{{ detail.reason }}</el-descriptions-item>
          <el-descriptions-item label="详细描述">{{ detail.description || '-' }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag size="small" :type="statusTag(detail.status)">{{ statusLabel(detail.status) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item v-if="detail.handlerId" label="处理人">
            {{ detail.handlerNickname }}（{{ detail.handledAt }}）
          </el-descriptions-item>
          <el-descriptions-item v-if="detail.handleResult" label="处理结论">
            {{ detail.handleResult }}
          </el-descriptions-item>
        </el-descriptions>
      </template>
    </el-dialog>

    <el-dialog v-model="showHandle" title="处理举报" width="520px">
      <template v-if="current">
        <el-alert
          :title="`${typeLabel(current.reportType)}举报：${targetText(current)}`"
          :description="`举报原因：${current.reason}`"
          type="info"
          :closable="false"
          class="handle-alert"
        />
        <el-form label-width="90px">
          <el-form-item label="处理结论">
            <el-radio-group v-model="form.upheld">
              <el-radio :value="true">举报成立</el-radio>
              <el-radio :value="false">举报不成立（驳回）</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item v-if="form.upheld" label="处置动作">
            <el-select v-model="form.action" style="width: 100%">
              <el-option
                v-for="opt in availableActions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="处理说明">
            <el-input
              v-model="form.handleResult"
              type="textarea"
              :rows="3"
              maxlength="200"
              :placeholder="form.upheld ? '可留空，后端会按处置动作生成默认结论' : '可留空，默认记录为举报不成立'"
            />
          </el-form-item>
        </el-form>
      </template>
      <template #footer>
        <el-button @click="showHandle = false">取消</el-button>
        <el-button type="primary" @click="submitHandle">提交处理</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.admin-reports h2 {
  margin-bottom: 20px;
}
.filter-bar {
  display: flex;
  gap: 16px;
  margin-bottom: 16px;
}
/* 被举报人历史次数标签：让"惯犯"在列表和详情里都能一眼看到 */
.repeat-tag {
  margin-left: 6px;
}
.pagination {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}
.handle-alert {
  margin-bottom: 16px;
}
</style>
