<script setup lang="ts">
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { cancelAdminTrade, getAdminDispute, getAdminTrades, resolveAdminDispute } from '@/api/admin'
import type {
  AdminDisputeDetailVO, AdminTradeQuery, AdminTradeVO, DisputeConclusion, DisputeExtraAction,
  RefundResolutionRequest, RefundStatus, TradeStatus,
} from '@/api/types'

const loading = ref(false)
const trades = ref<AdminTradeVO[]>([])
const total = ref(0)

const query = reactive<AdminTradeQuery>({
  status: '',
  keyword: '',
  current: 1,
  size: 10,
})

const statusOptions: { label: string; value: TradeStatus | '' }[] = [
  { label: '全部状态', value: '' },
  { label: '待卖家响应', value: 'PENDING_CONFIRM' },
  { label: '协商中', value: 'NEGOTIATING' },
  { label: '已预约', value: 'RESERVED' },
  { label: '待当面确认', value: 'MEETING' },
  { label: '已完成', value: 'COMPLETED' },
  { label: '已取消', value: 'CANCELLED' },
  { label: '已过期', value: 'EXPIRED' },
  { label: '已拒绝', value: 'REJECTED' },
]

const refundStatusOptions: { label: string; value: RefundStatus | '' }[] = [
  { label: '全部退货状态', value: '' },
  { label: '待管理员处理', value: 'NEEDS_MANUAL' },
  { label: '退货协商中', value: 'NEGOTIATING' },
  { label: '已达成退货约定', value: 'AGREED' },
  { label: '退货已完成', value: 'COMPLETED' },
  { label: '退款不成立', value: 'REJECTED' },
]

// ---- 超时争议处理：先看证据包，再裁决并留痕 ----
const showDispute = ref(false)
const disputeLoading = ref(false)
const dispute = ref<AdminDisputeDetailVO | null>(null)
const resolving = ref(false)
const resolutionForm = reactive<RefundResolutionRequest>({
  conclusion: 'REFUND_APPROVED',
  refundAmount: null,
  reason: '',
  extraAction: 'NONE',
})

const conclusionOptions: { label: string; value: DisputeConclusion }[] = [
  { label: '退款成立（可下调金额）', value: 'REFUND_APPROVED' },
  { label: '退款不成立（担保款放行给卖家）', value: 'REFUND_REJECTED' },
  { label: '退回双方继续协商', value: 'BACK_TO_NEGOTIATION' },
]

const openDispute = async (row: AdminTradeVO) => {
  disputeLoading.value = true
  showDispute.value = true
  try {
    const res = await getAdminDispute(row.id)
    dispute.value = res.data
    resolutionForm.conclusion = 'REFUND_APPROVED'
    resolutionForm.refundAmount = res.data.refundAmount
    resolutionForm.reason = ''
    resolutionForm.extraAction = 'NONE'
  } finally {
    disputeLoading.value = false
  }
}

const submitResolution = async () => {
  if (!dispute.value) return
  if (!resolutionForm.reason.trim()) {
    ElMessage.warning('请填写裁决理由')
    return
  }
  resolving.value = true
  try {
    await resolveAdminDispute(dispute.value.tradeId, { ...resolutionForm })
    ElMessage.success('裁决已记录')
    showDispute.value = false
    fetchData()
  } finally {
    resolving.value = false
  }
}

const extraActionOptions: { label: string; value: DisputeExtraAction }[] = [
  { label: '不加处置', value: 'NONE' },
  { label: '禁用买家账号', value: 'DISABLE_BUYER' },
  { label: '禁用卖家账号', value: 'DISABLE_SELLER' },
]

const timeText = (value: string | null) => (value ? value.replace('T', ' ').slice(0, 16) : '-')

/** 只有非终态交易能被管理员关闭，与后端 TradeStatus.isCancellable 保持一致 */
const cancellable = (status: TradeStatus) =>
  ['PENDING_CONFIRM', 'NEGOTIATING', 'RESERVED', 'MEETING'].includes(status)

const statusLabel = (status: TradeStatus) =>
  statusOptions.find((opt) => opt.value === status)?.label || status

const statusTag = (status: TradeStatus) => {
  const map: Record<string, string> = {
    PENDING_CONFIRM: 'warning',
    NEGOTIATING: 'warning',
    RESERVED: 'primary',
    MEETING: 'primary',
    COMPLETED: 'success',
    CANCELLED: 'info',
    EXPIRED: 'info',
    REJECTED: 'danger',
  }
  return map[status] || ''
}

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getAdminTrades(query)
    trades.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  query.current = 1
  fetchData()
}

const handleReset = () => {
  query.status = ''
  query.keyword = ''
  handleSearch()
}

const handleCancel = async (row: AdminTradeVO) => {
  const { value } = await ElMessageBox.prompt(
    '关闭后会释放被占用的商品、作废预约，并以系统留言通知买卖双方。可填写原因：',
    `关闭交易 ${row.tradeNo}`,
    {
      confirmButtonText: '关闭交易',
      cancelButtonText: '取消',
      inputPlaceholder: '例如：举报核实成立，交易存在违约',
      inputValidator: (text) => !text || text.length <= 200 || '原因不能超过200字',
    },
  )
  await cancelAdminTrade(row.id, value || undefined)
  ElMessage.success('交易已关闭')
  fetchData()
}

const handlePageChange = (page: number) => {
  query.current = page
  fetchData()
}

onMounted(fetchData)
</script>

<template>
  <div class="admin-trades">
    <h2>交易管理</h2>

    <div class="filter-bar">
      <el-input
        v-model="query.keyword"
        placeholder="按交易单号搜索"
        clearable
        style="width: 220px"
        @keyup.enter="handleSearch"
      />
      <el-select v-model="query.status" style="width: 150px">
        <el-option v-for="opt in statusOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
      </el-select>
      <el-select v-model="query.refundStatus" placeholder="退货协商" style="width: 160px">
        <el-option
          v-for="opt in refundStatusOptions"
          :key="opt.value"
          :label="opt.label"
          :value="opt.value"
        />
      </el-select>
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="handleReset">重置</el-button>
    </div>

    <el-table :data="trades" v-loading="loading" stripe>
      <el-table-column prop="tradeNo" label="交易单号" width="200" />
      <el-table-column prop="productTitle" label="商品" min-width="150" show-overflow-tooltip>
        <template #default="{ row }">{{ row.productTitle || '-' }}</template>
      </el-table-column>
      <el-table-column prop="buyerNickname" label="买家" width="110" />
      <el-table-column prop="sellerNickname" label="卖家" width="110" />
      <el-table-column label="金额" width="100">
        <template #default="{ row }">
          <span v-if="row.price !== null">&yen;{{ row.price }}</span>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="预约" min-width="180">
        <template #default="{ row }">
          <span v-if="row.appointmentDate">
            {{ row.appointmentDate }} · {{ row.appointmentLocation || '未指定' }}
          </span>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="120">
        <template #default="{ row }">
          <el-tag size="small" :type="statusTag(row.status)">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="退货协商" width="130">
        <template #default="{ row }">
          <el-tag
            v-if="row.refundStatus"
            size="small"
            :type="row.refundStatus === 'NEEDS_MANUAL' ? 'danger' : (row.refundStatus === 'COMPLETED' ? 'success' : 'warning')"
          >
            {{ row.refundStatus === 'NEEDS_MANUAL' ? '待管理员处理' : row.refundStatus }}
          </el-tag>
          <span v-else class="muted">-</span>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="创建时间" width="170" />
      <el-table-column label="操作" width="110" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.refundStatus === 'NEEDS_MANUAL'" link type="danger" @click="openDispute(row)">
            处理争议
          </el-button>
          <el-button v-if="cancellable(row.status)" link type="danger" @click="handleCancel(row)">
            关闭
          </el-button>
          <span v-else class="muted">-</span>
        </template>
      </el-table-column>
    </el-table>

    <el-drawer v-model="showDispute" title="处理退货争议（证据包）" size="640px">
      <div v-loading="disputeLoading">
        <template v-if="dispute">
          <!--
            交割验证：证据包里唯一来自"事件"而非"陈述"的材料。
            管理员据此判断"谁主张过交付、谁没有"，比读双方口头陈述可靠得多。
          -->
          <el-alert
            :type="dispute.handover?.verified ? 'success' : (dispute.handover ? 'warning' : 'error')"
            :closable="false"
            show-icon
            class="handover-verdict"
          >
            <template #title>
              <template v-if="dispute.handover?.verified">交割已当面核销</template>
              <template v-else-if="dispute.handover">卖家已出码，但买家从未核销</template>
              <template v-else>卖家从未生成交割码</template>
            </template>
            <p>
              <template v-if="dispute.handover?.verified">
                存在一条只有双方当面才可能产生的记录：{{ dispute.handover.redeemedByNickname }}
                于 {{ timeText(dispute.handover.redeemedAt) }} 核销了第
                {{ dispute.handover.codeVersion }} 版交割码。
                <template v-if="dispute.handover.buyerRemark">
                  买家备注：{{ dispute.handover.buyerRemark }}。
                </template>
              </template>
              <template v-else-if="dispute.handover">
                卖家于 {{ timeText(dispute.handover.generatedAt) }} 出码（第
                {{ dispute.handover.codeVersion }} 版），但没有任何核销记录——
                说明买家未到场，或卖家没把码当面交给买家。单据上看不出交付发生过。
              </template>
              <template v-else>
                卖家从未行使过交付主张动作，平台上没有他"已交付"的任何记录。
              </template>
            </p>
          </el-alert>

          <div
            v-if="dispute.handover?.photoUrls?.length"
            class="handover-photos"
          >
            <el-image
              v-for="url in dispute.handover.photoUrls"
              :key="url"
              :src="url"
              :preview-src-list="dispute.handover.photoUrls"
              fit="cover"
              class="handover-photo"
            />
          </div>

          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="交易单号">{{ dispute.tradeNo }}</el-descriptions-item>
            <el-descriptions-item label="交易状态">{{ dispute.tradeStatus }}</el-descriptions-item>
            <el-descriptions-item label="成交价">¥{{ dispute.finalPrice ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="协商退款">¥{{ dispute.refundAmount ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="买家">
              {{ dispute.buyerNickname }}
              <el-tag
                v-if="dispute.buyerNoShowCount"
                size="small"
                type="warning"
                class="stat-tag"
              >
                未履约 {{ dispute.buyerNoShowCount }} 次
              </el-tag>
              <el-tag
                v-if="dispute.buyerDisputeLostCount"
                size="small"
                type="danger"
                class="stat-tag"
              >
                败诉 {{ dispute.buyerDisputeLostCount }} 次
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="卖家">
              {{ dispute.sellerNickname }}
              <el-tag
                v-if="dispute.sellerNoShowCount"
                size="small"
                type="warning"
                class="stat-tag"
              >
                未履约 {{ dispute.sellerNoShowCount }} 次
              </el-tag>
              <el-tag
                v-if="dispute.sellerDisputeLostCount"
                size="small"
                type="danger"
                class="stat-tag"
              >
                败诉 {{ dispute.sellerDisputeLostCount }} 次
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="约定当面退还">{{ timeText(dispute.agreedMeetAt) }}</el-descriptions-item>
            <el-descriptions-item label="超期转管理员">{{ timeText(dispute.manualDeadline) }}</el-descriptions-item>
            <el-descriptions-item label="买家确认已退还">
              {{ dispute.buyerConfirmed ? '已确认' : '未确认' }}
            </el-descriptions-item>
            <el-descriptions-item label="卖家确认已收回">
              {{ dispute.sellerConfirmed ? '已确认' : '未确认' }}
            </el-descriptions-item>
          </el-descriptions>

          <h4>退货方案历史</h4>
          <el-table :data="dispute.returnProposals" size="small" border>
            <el-table-column prop="version" label="轮次" width="60" />
            <el-table-column prop="proposerNickname" label="提出人" width="90" />
            <el-table-column label="退款金额" width="100">
              <template #default="{ row }">¥{{ row.amount }}</template>
            </el-table-column>
            <el-table-column label="当面退还" min-width="160">
              <template #default="{ row }">
                {{ row.tradeDate }} {{ row.tradeTimeStart }} · {{ row.locationName || row.locationText || '-' }}
              </template>
            </el-table-column>
            <el-table-column prop="status" label="状态" width="100" />
            <el-table-column prop="message" label="说明" min-width="140" show-overflow-tooltip />
          </el-table>

          <h4>支付记录</h4>
          <el-table :data="dispute.payments" size="small" border>
            <el-table-column prop="payTypeLabel" label="类型" width="80" />
            <el-table-column prop="payChannelLabel" label="渠道" width="90" />
            <el-table-column label="金额" width="90">
              <template #default="{ row }">¥{{ row.amount }}</template>
            </el-table-column>
            <el-table-column prop="status" label="状态" width="150" />
            <el-table-column label="凭证" width="80">
              <template #default="{ row }">
                <a v-if="row.voucherUrl" :href="row.voucherUrl" target="_blank">查看</a>
                <span v-else>-</span>
              </template>
            </el-table-column>
          </el-table>

          <h4>协商与系统记录</h4>
          <div class="dispute-timeline">
            <div v-for="m in dispute.messages" :key="m.id" class="dispute-message">
              <span class="time">{{ timeText(m.createdAt) }}</span>
              <span class="sender">{{ m.senderNickname || '系统' }}</span>
              <span>{{ m.content }}</span>
            </div>
          </div>

          <template v-if="dispute.resolutions.length">
            <h4>历史裁决</h4>
            <div v-for="r in dispute.resolutions" :key="r.id" class="dispute-message">
              <span class="time">{{ timeText(r.createdAt) }}</span>
              <span class="sender">{{ r.handlerNickname }}</span>
              <span>
                {{ r.conclusion }}（{{ r.refundStatusBefore }} → {{ r.refundStatusAfter }}）
                <b v-if="r.refundAmount">¥{{ r.refundAmount }}</b>：{{ r.reason }}
              </span>
            </div>
          </template>

          <h4>裁决</h4>
          <el-form label-width="100px">
            <el-form-item label="结论">
              <el-radio-group v-model="resolutionForm.conclusion">
                <el-radio v-for="opt in conclusionOptions" :key="opt.value" :value="opt.value">
                  {{ opt.label }}
                </el-radio>
              </el-radio-group>
            </el-form-item>
            <el-form-item v-if="resolutionForm.conclusion === 'REFUND_APPROVED'" label="裁定退款金额">
              <el-input-number v-model="resolutionForm.refundAmount" :min="0.01" :precision="2" />
              <span class="pay-hint">可不高于成交价，支持部分退款</span>
            </el-form-item>
            <el-form-item label="附加处置">
              <el-select v-model="resolutionForm.extraAction" style="width: 220px">
                <el-option
                  v-for="opt in extraActionOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="裁决理由">
              <el-input v-model="resolutionForm.reason" type="textarea" :rows="3" maxlength="500" />
            </el-form-item>
          </el-form>
          <div class="drawer-footer">
            <el-button @click="showDispute = false">关闭</el-button>
            <el-button type="primary" :loading="resolving" @click="submitResolution">提交裁决</el-button>
          </div>
        </template>
      </div>
    </el-drawer>

    <div class="pagination" v-if="total > (query.size || 10)">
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
.admin-trades h2 {
  margin-bottom: 20px;
}
.filter-bar {
  display: flex;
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
/* ---- 交割验证证据 ---- */
.handover-verdict {
  margin-bottom: 12px;
}
.handover-verdict p {
  margin: 4px 0 0;
  line-height: 1.7;
}
.handover-photos {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}
.handover-photo {
  width: 76px;
  height: 76px;
  border-radius: 4px;
  border: 1px solid #ebeef5;
}
.stat-tag {
  margin-left: 6px;
}
.dispute-timeline {
  max-height: 220px;
  overflow-y: auto;
  border: 1px solid #ebeef5;
  border-radius: 4px;
  padding: 8px 10px;
}
.dispute-message {
  font-size: 12px;
  color: #606266;
  line-height: 1.8;
}
.dispute-message .time {
  color: #c0c4cc;
  margin-right: 8px;
}
.dispute-message .sender {
  color: #303133;
  font-weight: 600;
  margin-right: 6px;
}
.drawer-footer {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
.pay-hint {
  margin-left: 10px;
  font-size: 12px;
  color: #909399;
}
h4 {
  margin: 18px 0 8px;
  font-size: 14px;
  color: #303133;
}
</style>
