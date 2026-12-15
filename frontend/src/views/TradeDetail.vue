<script setup lang="ts">
import { ref, reactive, onMounted, onUnmounted, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getTradeDetail, createProposal, acceptProposal, rejectProposal,
  sendMessage, cancelTrade, confirmByBuyer, confirmBySeller, urgeTrade,
  createReturnProposal, acceptReturnProposal, rejectReturnProposal,
  confirmReturnByBuyer, confirmReturnBySeller,
} from '@/api/trade'
import { createRating } from '@/api/rating'
import { getTradeRiskTips, suggestSchedule, summarizeTrade } from '@/api/ai'
import { getHandover, issueHandoverCode, redeemHandover } from '@/api/handover'
import { getLocations } from '@/api/category'
import { uploadImage } from '@/api/file'
import {
  confirmPaymentRefund, declarePayment,
  rejectPaymentRefund, requestPaymentRefund,
} from '@/api/payment'
import type {
  PaymentChannel, PaymentType,
  TradeDetailVO, TradePaymentCreateRequest, TradeUrgencyVO,
  ProposalCreateRequest, RatingCreateRequest, CampusTradeLocation,
  RiskTipVO, HandoverCodeVO,
  ScheduleSuggestionVO,
} from '@/api/types'
import TradeProposalCard from '@/components/TradeProposalCard.vue'
import TradeTimeline from '@/components/TradeTimeline.vue'
import TradeAppointmentCard from '@/components/TradeAppointmentCard.vue'
import SellerRatingCard from '@/components/SellerRatingCard.vue'

const route = useRoute()
const router = useRouter()
const loading = ref(true)
const trade = ref<TradeDetailVO | null>(null)
const locations = ref<CampusTradeLocation[]>([])

/** AI 协商摘要（SRS 21.2）：只展示归纳结果，不改动任何交易数据 */
const aiSummaryVisible = ref(false)
const aiSummaryLoading = ref(false)
const aiSummary = ref('')

/** 交易风险提示（SRS 21.5）：规则 + AI，只做提示，不改任何交易数据 */
const riskVisible = ref(false)
const riskLoading = ref(false)
const riskTips = ref<RiskTipVO[]>([])
const riskAiUsed = ref(true)

/** AI 时间/地点推荐（SRS 21.3）：候选方案需用户确认后才填进提方案表单 */
const scheduleVisible = ref(false)
const scheduleLoading = ref(false)
const scheduleForm = reactive({ availableTimes: '', preferredLocation: '' })
const scheduleOptions = ref<ScheduleSuggestionVO[]>([])

/**
 * 当面交割验证：卖家出码、买家当面核销。
 * 交割码明文只在出码响应里出现一次，因此用弹窗展示并提示"不要外传"。
 */
const handoverLoading = ref(false)
const handoverCodeVisible = ref(false)
const handoverCode = ref<HandoverCodeVO | null>(null)
const redeemVisible = ref(false)
const redeemLoading = ref(false)
const redeemForm = reactive({ code: '', remark: '' })
const redeemPhotos = ref<string[]>([])
const redeemLocation = ref<{ latitude: number; longitude: number } | null>(null)

const showProposalDialog = ref(false)
const proposalForm = reactive<ProposalCreateRequest>({
  price: null,
  tradeDate: '',
  tradeTimeStart: '',
  tradeTimeEnd: null,
  campusLocationId: null,
  locationText: '',
  message: '',
  payChannel: null,
  payTiming: null,
  depositAmount: null,
})

const showRatingDialog = ref(false)
const ratingForm = reactive<RatingCreateRequest>({
  overallScore: 5,
  descriptionScore: 5,
  communicationScore: 5,
  punctualityScore: 5,
  content: '',
})

const messageInput = ref('')
const sendingMessage = ref(false)

// 加急提醒：短信是模拟下发的，结果用弹窗告知用户走的是哪条渠道
const showUrgeDialog = ref(false)
const urging = ref(false)
const urgeResult = ref<TradeUrgencyVO | null>(null)

/**
 * 距离下次可加急还有几分钟。
 * 页面在协商期间每 5 秒轮询一次并整体替换 trade，因此这个 computed 会跟着刷新。
 */
const urgeWaitMinutes = computed(() => {
  const next = trade.value?.nextUrgeAllowedAt
  if (!next) return 0
  const diff = new Date(next).getTime() - Date.now()
  return diff > 0 ? Math.ceil(diff / 60000) : 0
})

// ---- 支付与担保（模拟担保：平台记录与确认，不实际代收资金） ----
const showPayDialog = ref(false)
const declaring = ref(false)
const voucherUploading = ref(false)
const showGlossary = ref(false)
const payForm = reactive<TradePaymentCreateRequest>({
  payType: 'FULL',
  payChannel: 'ALIPAY',
  amount: 0,
  thirdPartyNo: '',
  voucherUrl: '',
  remark: '',
})

const payTypeOptions: { label: string; value: PaymentType }[] = [
  { label: '定金（有担保效力，适用定金罚则）', value: 'EARNEST' },
  { label: '订金（预付款性质，无担保效力）', value: 'DEPOSIT' },
  { label: '尾款', value: 'BALANCE' },
  { label: '全款', value: 'FULL' },
  { label: '其他', value: 'OTHER' },
]

const payChannelOptions: { label: string; value: PaymentChannel }[] = [
  { label: '支付宝', value: 'ALIPAY' },
  { label: '微信', value: 'WECHAT' },
  { label: '银行卡', value: 'BANK' },
  { label: '其他', value: 'OTHER' },
]

const paymentStatusLabel = (status: string) =>
  ({
    DECLARED: '已声明付款',
    ESCROWED: '已进入平台担保',
    REFUND_REQUESTED: '退款待确认',
    REFUNDED: '已退款登记',
    RELEASED: '已放款给卖家',
  })[status] || status

const paymentStatusTag = (status: string) =>
  ({
    DECLARED: 'warning',
    ESCROWED: 'success',
    REFUND_REQUESTED: 'warning',
    REFUNDED: 'info',
    RELEASED: 'success',
  })[status] || ''

const openPayDialog = () => {
  const outstanding = trade.value?.paymentSummary?.outstandingAmount
  payForm.payType = 'FULL'
  payForm.payChannel = (trade.value?.sellerPaymentAccounts?.[0]?.channel as PaymentChannel) || 'ALIPAY'
  payForm.amount = outstanding && outstanding > 0 ? outstanding : (trade.value?.paymentSummary?.payableAmount ?? 0)
  payForm.thirdPartyNo = ''
  payForm.voucherUrl = ''
  payForm.remark = ''
  showPayDialog.value = true
}

const handleVoucherUpload = async (options: { file: File }) => {
  voucherUploading.value = true
  try {
    const res = await uploadImage(options.file)
    payForm.voucherUrl = res.data
  } finally {
    voucherUploading.value = false
  }
}

const submitPayment = async () => {
  if (!trade.value) return
  if (!payForm.amount || payForm.amount <= 0) {
    ElMessage.warning('请填写支付金额')
    return
  }
  declaring.value = true
  try {
    await declarePayment(trade.value.id, { ...payForm })
    ElMessage.success('已登记支付，款项进入平台担保（模拟）')
    showPayDialog.value = false
    fetchTrade()
  } finally {
    declaring.value = false
  }
}

const handleRequestRefund = async (paymentId: number) => {
  if (!trade.value) return
  const { value } = await ElMessageBox.prompt(
    '退款申请会交给卖家处理；卖家同意后退款登记生效，拒绝则需线下协商或通过举报反馈。',
    '发起退款申请',
    { confirmButtonText: '提交申请', cancelButtonText: '取消', inputPlaceholder: '请说明退款原因（可选）' },
  )
  await requestPaymentRefund(trade.value.id, paymentId, value || undefined)
  ElMessage.success('退款申请已提交，等待卖家处理')
  fetchTrade()
}

const handleConfirmRefund = async (paymentId: number) => {
  if (!trade.value) return
  await ElMessageBox.confirm('同意退款？平台会记录退款事实，实际退款请线下完成。', '同意退款', { type: 'warning' })
  await confirmPaymentRefund(trade.value.id, paymentId)
  ElMessage.success('已同意退款')
  fetchTrade()
}

const handleRejectRefund = async (paymentId: number) => {
  if (!trade.value) return
  const { value } = await ElMessageBox.prompt('拒绝退款后款项仍留在担保中，请说明理由。', '拒绝退款', {
    confirmButtonText: '拒绝',
    cancelButtonText: '取消',
    inputPlaceholder: '拒绝理由（可选）',
  })
  await rejectPaymentRefund(trade.value.id, paymentId, value || undefined)
  ElMessage.success('已拒绝退款申请')
  fetchTrade()
}

const escrowLabel = (status: string) =>
  ({ IN_ESCROW: '担保中（模拟）', RELEASED: '已放款（模拟）', NEEDS_MANUAL: '需人工处理' })[status] || status

/** 定金/订金/全款说明：三者法律效果不同，协商阶段必须让双方看清 */
const paymentGlossary = [
  {
    name: '定金',
    nature: '担保性质，定金合同自实际交付时成立',
    breach: '适用定金罚则：给付方违约无权要求返还，收受方违约应双倍返还',
    risk: '不得超过标的额的 20%，超过部分不产生定金效力；写错成"订金"即失去罚则',
  },
  {
    name: '订金',
    nature: '一般视为预付款，无担保效力',
    breach: '交易未成时通常应当返还，不适用定金罚则',
    risk: '约束力弱，容易被一方反悔',
  },
  {
    name: '全款',
    nature: '一次性付清，无尾款环节',
    breach: '交付与退款按双方约定及法律处理',
    risk: '买方风险最高（先付款后拿货），建议当面验货后再付款',
  },
]

const latestProposalId = computed(() => {
  if (!trade.value) return null
  const proposed = trade.value.proposals.filter((p) => p.status === 'PROPOSED')
  const last = proposed[proposed.length - 1]
  return last ? last.id : null
})

// ---- 退货协商：与购买同构（多轮方案 → 接受 → 当面退还双确认） ----
const showReturnDialog = ref(false)
const returnForm = reactive<ProposalCreateRequest>({
  price: null,
  tradeDate: '',
  tradeTimeStart: '',
  tradeTimeEnd: null,
  campusLocationId: null,
  locationText: '',
  message: '',
})

const latestReturnProposalId = computed(() => {
  const list = trade.value?.returnNegotiation?.proposals ?? []
  const proposed = list.filter((p) => p.status === 'PROPOSED')
  const last = proposed[proposed.length - 1]
  return last ? last.id : null
})

const refundStatusLabel = (status: string | null) =>
  ({
    NEGOTIATING: '退货协商中',
    AGREED: '已达成退货约定',
    MEETING: '待当面退还确认',
    COMPLETED: '退货已完成',
    NEEDS_MANUAL: '已转管理员处理',
  } as Record<string, string>)[status || ''] || '未发起'

const refundStatusTag = (status: string | null) =>
  ({ NEGOTIATING: 'warning', AGREED: 'primary', MEETING: 'warning', COMPLETED: 'success', NEEDS_MANUAL: 'danger' } as Record<string, string>)[status || ''] || 'info'

const openReturnDialog = () => {
  const payable = trade.value?.paymentSummary?.payableAmount
  returnForm.price = payable ?? null
  returnForm.tradeDate = ''
  returnForm.tradeTimeStart = ''
  returnForm.tradeTimeEnd = null
  returnForm.campusLocationId = null
  returnForm.locationText = ''
  returnForm.message = ''
  showReturnDialog.value = true
}

const submitReturnProposal = async () => {
  if (!trade.value) return
  if (!returnForm.price || returnForm.price <= 0) {
    ElMessage.warning('请填写退款金额')
    return
  }
  if (!returnForm.tradeDate || !returnForm.tradeTimeStart) {
    ElMessage.warning('请填写当面退还的日期与时间')
    return
  }
  await createReturnProposal(trade.value.id, { ...returnForm })
  ElMessage.success('退货方案已提交')
  showReturnDialog.value = false
  fetchTrade()
}

const handleAcceptReturn = async (proposalId: number) => {
  if (!trade.value) return
  await ElMessageBox.confirm('接受该退货方案？接受后按约定时间当面退还。', '接受退货方案', { type: 'warning' })
  await acceptReturnProposal(trade.value.id, proposalId)
  ElMessage.success('已接受退货方案')
  fetchTrade()
}

const handleRejectReturn = async (proposalId: number) => {
  if (!trade.value) return
  await ElMessageBox.confirm('拒绝该退货方案后，可继续提出新方案协商。', '拒绝退货方案', { type: 'warning' })
  await rejectReturnProposal(trade.value.id, proposalId)
  ElMessage.success('已拒绝，可继续协商')
  fetchTrade()
}

const handleConfirmReturn = async () => {
  if (!trade.value) return
  await ElMessageBox.confirm('确认当面已完成退还？双方都确认后退款登记生效。', '确认当面退还', { type: 'warning' })
  if (trade.value.role === 'BUYER') {
    await confirmReturnByBuyer(trade.value.id)
  } else {
    await confirmReturnBySeller(trade.value.id)
  }
  ElMessage.success('已确认')
  fetchTrade()
}

const fetchTrade = async (silent = false) => {
  if (!silent) loading.value = true
  try {
    const id = Number(route.params.id)
    const res = await getTradeDetail(id)
    trade.value = res.data
  } finally {
    if (!silent) loading.value = false
  }
}

// 协商期间轮询刷新：无 WebSocket 的前提下用短轮询让双方消息/方案准实时可见
const ONGOING_STATUS = ['PENDING_CONFIRM', 'NEGOTIATING', 'RESERVED', 'MEETING']
const POLL_INTERVAL_MS = 5000
let pollTimer: number | undefined
const stopPolling = () => {
  if (pollTimer !== undefined) {
    window.clearInterval(pollTimer)
    pollTimer = undefined
  }
}
const startPolling = () => {
  stopPolling()
  // 页面在后台时不轮询：用户看不到，请求纯属浪费
  if (document.hidden) return
  pollTimer = window.setInterval(() => {
    // 首次加载还没回来时先不动，下个周期再看
    if (!trade.value) return
    // 交易到了终态就没有会变的内容了，把定时器收掉而不是让它空转
    if (!ONGOING_STATUS.includes(trade.value.status)) {
      stopPolling()
      return
    }
    fetchTrade(true).catch(() => {})
  }, POLL_INTERVAL_MS)
}

// 前后台切换：切走时暂停轮询，切回来先立刻刷新一次再恢复，
// 否则用户切回来要等一整个周期才能看到对方的新消息
const handleVisibilityChange = () => {
  if (document.hidden) {
    stopPolling()
  } else {
    fetchTrade(true).catch(() => {})
    startPolling()
  }
}

const handleCreateProposal = async () => {
  if (!trade.value) return
  if (!proposalForm.tradeDate || !proposalForm.tradeTimeStart) {
    ElMessage.warning('请填写交易日期和时间')
    return
  }
  await createProposal(trade.value.id, {
    ...proposalForm,
    price: proposalForm.price ?? null,
  })
  ElMessage.success('方案已提交')
  showProposalDialog.value = false
  fetchTrade()
}

const handleAccept = async (proposalId: number) => {
  if (!trade.value) return
  await ElMessageBox.confirm('确定接受该方案？', '确认')
  await acceptProposal(trade.value.id, proposalId)
  ElMessage.success('已接受方案')
  fetchTrade()
}

const handleReject = async (proposalId: number) => {
  if (!trade.value) return
  await ElMessageBox.confirm('确定拒绝该方案？', '确认', { type: 'warning' })
  await rejectProposal(trade.value.id, proposalId)
  ElMessage.success('已拒绝方案')
  fetchTrade()
}

const handleSendMessage = async () => {
  if (!trade.value || !messageInput.value.trim()) return
  sendingMessage.value = true
  try {
    await sendMessage(trade.value.id, messageInput.value.trim())
    messageInput.value = ''
    fetchTrade()
  } finally {
    sendingMessage.value = false
  }
}

const handleUrge = async () => {
  if (!trade.value || urging.value) return
  urging.value = true
  try {
    const res = await urgeTrade(trade.value.id)
    urgeResult.value = res.data
    showUrgeDialog.value = true
    // 立刻回写冷却时间，按钮无需等到下一次轮询才置灰
    trade.value.nextUrgeAllowedAt = res.data.nextAllowedAt
    fetchTrade(true).catch(() => {})
  } finally {
    urging.value = false
  }
}

/**
 * AI 协商摘要（SRS 21.2）：把方案与留言交给 AI 归纳成事实性摘要。
 * AI 只产出文本，不改变交易状态；出错时保持页面原样，协商照常进行。
 */
const handleSummary = async () => {
  if (!trade.value || aiSummaryLoading.value) return
  aiSummaryLoading.value = true
  try {
    const res = await summarizeTrade(trade.value.id)
    aiSummary.value = res.data
    aiSummaryVisible.value = true
  } catch {
    /* AI 不可用时拦截器已提示，不影响正常协商 */
  } finally {
    aiSummaryLoading.value = false
  }
}

const handleRiskTips = async () => {
  if (!trade.value || riskLoading.value) return
  riskLoading.value = true
  try {
    const res = await getTradeRiskTips(trade.value.id)
    riskTips.value = res.data.tips
    riskAiUsed.value = res.data.aiUsed
    riskVisible.value = true
  } catch {
    /* 失败提示由拦截器处理 */
  } finally {
    riskLoading.value = false
  }
}

const riskLevelLabel = (level: string) =>
  ({ HIGH: '高', MEDIUM: '中', INFO: '提示' })[level] || level

const riskTagType = (level: string) =>
  ({ HIGH: 'danger', MEDIUM: 'warning', INFO: 'info' })[level] || 'info'

const handleSuggestSchedule = async () => {
  if (!trade.value || scheduleLoading.value) return
  if (!scheduleForm.availableTimes.trim()) {
    ElMessage.warning('请先填写你的可用时间')
    return
  }
  scheduleLoading.value = true
  try {
    const res = await suggestSchedule(trade.value.id, {
      availableTimes: scheduleForm.availableTimes.trim(),
      preferredLocation: scheduleForm.preferredLocation.trim() || null,
    })
    scheduleOptions.value = res.data
    if (res.data.length === 0) {
      ElMessage.warning('没有生成有效方案，请把可用时间写得更具体一些')
    }
  } catch {
    /* 失败提示由拦截器处理 */
  } finally {
    scheduleLoading.value = false
  }
}

/** 采用某个候选：只填进提方案表单，仍然由正常接口提交并重新校验 */
const applyScheduleOption = (option: ScheduleSuggestionVO) => {
  proposalForm.tradeDate = option.tradeDate
  // 时间选择器的格式是 HH:mm:ss，后端推荐给的是 HH:mm
  proposalForm.tradeTimeStart = option.tradeTimeStart.length === 5
    ? `${option.tradeTimeStart}:00`
    : option.tradeTimeStart
  proposalForm.campusLocationId = option.locationId
  scheduleVisible.value = false
  showProposalDialog.value = true
  ElMessage.success('已填入候选时间与地点，确认价格后提交方案')
}

const handleCancel = async () => {
  if (!trade.value) return
  await ElMessageBox.confirm('确定取消该交易？', '警告', { type: 'warning' })
  await cancelTrade(trade.value.id)
  ElMessage.success('交易已取消')
  fetchTrade()
}

// ---- 当面交割验证 ----

/**
 * 卖家出码。明文码只返回一次，所以立刻弹窗展示，
 * 并明确提示"当面出示、不要通过聊天或截图发送"。
 */
const handleIssueHandoverCode = async () => {
  if (!trade.value || handoverLoading.value) return
  handoverLoading.value = true
  try {
    const res = await issueHandoverCode(trade.value.id)
    handoverCode.value = res.data
    handoverCodeVisible.value = true
    fetchTrade()
  } finally {
    handoverLoading.value = false
  }
}

/** 打开核销弹窗，并在浏览器允许时顺手取一次定位作为交叉验证的旁证 */
const openRedeemDialog = () => {
  redeemForm.code = ''
  redeemForm.remark = ''
  redeemPhotos.value = []
  redeemLocation.value = null
  redeemVisible.value = true
  if (navigator.geolocation) {
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        redeemLocation.value = {
          latitude: pos.coords.latitude,
          longitude: pos.coords.longitude,
        }
      },
      () => {
        // 定位被拒绝或不可用时不影响核销——位置只是可选旁证
        redeemLocation.value = null
      },
      { timeout: 5000 },
    )
  }
}

/** 交接照片上传：复用商品图片的通用上传接口 */
const handleRedeemPhotoChange = async (options: { file: File }) => {
  const res = await uploadImage(options.file)
  if (redeemPhotos.value.length >= 3) {
    ElMessage.warning('交接照片最多 3 张')
    return
  }
  redeemPhotos.value.push(res.data)
}

const handleRedeemHandover = async () => {
  if (!trade.value || redeemLoading.value) return
  if (!redeemForm.code.trim()) {
    ElMessage.warning('请输入卖家当面出示的交割码')
    return
  }
  redeemLoading.value = true
  try {
    await redeemHandover(trade.value.id, {
      code: redeemForm.code.trim(),
      remark: redeemForm.remark.trim() || null,
      photoUrls: redeemPhotos.value,
      latitude: redeemLocation.value?.latitude ?? null,
      longitude: redeemLocation.value?.longitude ?? null,
    })
    ElMessage.success('交割已核销，现在可以确认收货了')
    redeemVisible.value = false
    fetchTrade()
  } catch (e) {
    // 错误提示由响应拦截器统一弹出，这里只需刷新以同步失败次数
    fetchTrade()
  } finally {
    redeemLoading.value = false
  }
}

/** 手动补一次交割状态，确保弹窗里的按钮状态是最新的 */
const refreshHandover = async () => {
  if (!trade.value) return
  const res = await getHandover(trade.value.id)
  if (trade.value) {
    trade.value.handover = res.data
  }
}

const handleConfirmBuyer = async () => {
  if (!trade.value) return
  await confirmByBuyer(trade.value.id)
  ElMessage.success('买家已确认')
  fetchTrade()
}

const handleConfirmSeller = async () => {
  if (!trade.value) return
  await confirmBySeller(trade.value.id)
  ElMessage.success('卖家已确认')
  fetchTrade()
}

const handleSubmitRating = async () => {
  if (!trade.value) return
  await createRating(trade.value.id, {
    ...ratingForm,
    descriptionScore: trade.value.role === 'BUYER' ? ratingForm.descriptionScore : null,
  })
  ElMessage.success('评价已提交')
  showRatingDialog.value = false
  fetchTrade()
}

const statusLabel = (s: string) => {
  const map: Record<string, string> = {
    PENDING_CONFIRM: '待卖家确认', NEGOTIATING: '协商中', RESERVED: '已预约',
    MEETING: '交易中', COMPLETED: '已完成', CANCELLED: '已取消', EXPIRED: '已过期', REJECTED: '已拒绝',
  }
  return map[s] || s
}

onMounted(() => {
  fetchTrade()
  startPolling()
  document.addEventListener('visibilitychange', handleVisibilityChange)
  getLocations()
    .then((res) => { locations.value = res.data })
    .catch(() => { /* 地点拉取失败不阻断页面 */ })
})

onUnmounted(() => {
  document.removeEventListener('visibilitychange', handleVisibilityChange)
  stopPolling()
})
</script>

<template>
  <div class="trade-detail" v-loading="loading">
    <template v-if="trade">
      <div class="trade-header">
        <div>
          <h2>交易 {{ trade.tradeNo }}</h2>
          <el-tag size="large">{{ statusLabel(trade.status) }}</el-tag>
        </div>
        <div class="header-actions">
          <el-button :loading="riskLoading" @click="handleRiskTips">风险提示</el-button>
          <el-button :loading="aiSummaryLoading" @click="handleSummary">AI 协商摘要</el-button>
          <el-button v-if="trade.canPropose" @click="scheduleVisible = true">AI 推荐时间地点</el-button>
          <el-button
            v-if="trade.canUrge"
            type="warning"
            plain
            :loading="urging"
            :disabled="urgeWaitMinutes > 0"
            @click="handleUrge"
          >
            {{ urgeWaitMinutes > 0 ? `已提醒 · ${urgeWaitMinutes} 分钟后可再提醒` : '加急提醒' }}
          </el-button>
          <el-button v-if="trade.canCancel" type="danger" plain @click="handleCancel">取消交易</el-button>
          <el-button v-if="trade.canPropose" type="primary" @click="showProposalDialog = true">提出方案</el-button>
          <el-button
            v-if="trade.canConfirmNow && trade.role === 'BUYER'"
            type="success"
            @click="handleConfirmBuyer"
          >
            买家确认
          </el-button>
          <el-button
            v-if="trade.canConfirmNow && trade.role === 'SELLER'"
            type="success"
            @click="handleConfirmSeller"
          >
            卖家确认
          </el-button>
          <!-- 交割未核销时按钮置灰并说明原因，而不是等用户点下去才报错 -->
          <el-tooltip
            v-if="trade.canConfirm && !trade.canConfirmNow"
            :content="trade.confirmBlockedReason || '请先完成交割核销'"
            placement="bottom"
          >
            <span>
              <el-button type="success" disabled>
                {{ trade.role === 'BUYER' ? '买家确认' : '卖家确认' }}
              </el-button>
            </span>
          </el-tooltip>
          <el-button v-if="trade.canRate" type="warning" @click="showRatingDialog = true">评价</el-button>
        </div>
      </div>

      <div class="trade-layout">
        <div class="main-col">
          <el-card shadow="never" class="section-card">
            <template #header><span>商品信息</span></template>
            <div class="product-info">
              <img v-if="trade.productImage" :src="trade.productImage" class="product-img" />
              <div>
                <router-link :to="`/products/${trade.productId}`" class="product-link">
                  {{ trade.productTitle }}
                </router-link>
                <div class="product-meta">
                  <span v-if="trade.productPrice">原价 &yen;{{ trade.productPrice }}</span>
                  <span v-if="trade.productCondition">{{ trade.productCondition }}</span>
                </div>
              </div>
            </div>
          </el-card>

          <el-card v-if="trade.appointment" shadow="never" class="section-card">
            <TradeAppointmentCard :appointment="trade.appointment" />
          </el-card>

          <!-- 当面交割验证：把"确认声明"升级为"双方共同参与、只可能发生在现场的事件" -->
          <el-card
            v-if="trade.status === 'RESERVED' || trade.status === 'MEETING'"
            shadow="never"
            class="section-card"
          >
            <template #header>
              <div class="handover-header">
                <span>当面交割验证</span>
                <el-tag v-if="trade.handover?.verified" type="success" size="small">交割已核销</el-tag>
                <el-tag v-else-if="trade.handover" type="warning" size="small">等待买家核销</el-tag>
                <el-tag v-else type="info" size="small">尚未出码</el-tag>
              </div>
            </template>

            <el-alert type="info" :closable="false" show-icon class="handover-alert">
              <template #title>为什么要核销交割码</template>
              <p>
                面交没有物流单号。卖家出码、买家当面核销之后，平台就有了一条
                <b>只有双方在场才可能产生</b>的记录——它既是确认收货的依据，也是出现争议时
                管理员裁定钱款去向的依据。没有这条记录，双方都只点确认，交易无法完成。
              </p>
            </el-alert>

            <!-- 已核销：展示客观凭据 -->
            <el-descriptions v-if="trade.handover?.verified" :column="1" border size="small">
              <el-descriptions-item label="核销人">
                {{ trade.handover.redeemedByNickname || '买家' }}
              </el-descriptions-item>
              <el-descriptions-item label="核销时间">
                {{ trade.handover.redeemedAt?.replace('T', ' ').slice(0, 19) }}
              </el-descriptions-item>
              <el-descriptions-item label="码版本">
                第 {{ trade.handover.codeVersion }} 次生成
              </el-descriptions-item>
              <el-descriptions-item label="位置记录">
                {{ trade.handover.locationCaptured ? '已记录核销位置' : '未记录（对方未授权定位）' }}
              </el-descriptions-item>
              <el-descriptions-item v-if="trade.handover.buyerRemark" label="核销备注">
                {{ trade.handover.buyerRemark }}
              </el-descriptions-item>
              <el-descriptions-item v-if="trade.handover.photoUrls?.length" label="交接照片">
                <div class="handover-photos">
                  <el-image
                    v-for="url in trade.handover.photoUrls"
                    :key="url"
                    :src="url"
                    :preview-src-list="trade.handover.photoUrls"
                    fit="cover"
                    class="handover-photo"
                  />
                </div>
              </el-descriptions-item>
            </el-descriptions>

            <!-- 未核销：给出当前该谁动作 -->
            <div v-else class="handover-actions">
              <p class="handover-hint">
                <template v-if="trade.handover">
                  卖家已生成交割码（第 {{ trade.handover.codeVersion }} 次）。
                  <template v-if="trade.role === 'BUYER'">
                    请当面从卖家处获取 6 位数字码并核销，核销后才能确认收货。
                  </template>
                  <template v-else>
                    请当面出示交割码给买家核销。
                  </template>
                </template>
                <template v-else>
                  <template v-if="trade.role === 'SELLER'">
                    到达约定地点后先生成交割码，当面出示给买家核销。
                  </template>
                  <template v-else>
                    等待卖家生成交割码；拿到码后在此核销。
                  </template>
                </template>
              </p>
              <div class="handover-buttons">
                <el-button
                  v-if="trade.handover?.canIssueCode"
                  type="primary"
                  :loading="handoverLoading"
                  @click="handleIssueHandoverCode"
                >
                  {{ trade.handover && trade.handover.codeVersion > 0 ? '重新生成交割码' : '生成交割码' }}
                </el-button>
                <el-button
                  v-if="trade.handover?.canRedeem"
                  type="success"
                  @click="openRedeemDialog"
                >
                  核销交割码
                </el-button>
              </div>
            </div>
          </el-card>

          <el-card shadow="never" class="section-card">
            <template #header>
              <div class="pay-header">
                <span>支付与担保（模拟）</span>
                <el-button link type="primary" @click="showGlossary = true">定金 / 订金 / 全款区别</el-button>
              </div>
            </template>

            <div class="pay-progress">
              <div class="pay-amounts">
                <span>应付
                  <b>{{ trade.paymentSummary.payableAmount === null ? '未确定' : `¥${trade.paymentSummary.payableAmount}` }}</b>
                </span>
                <span>已确认到账 <b class="ok">&yen;{{ trade.paymentSummary.confirmedAmount }}</b></span>
                <span v-if="trade.paymentSummary.outstandingAmount">还差
                  <b class="warn">&yen;{{ trade.paymentSummary.outstandingAmount }}</b>
                </span>
              </div>
              <el-tag
                v-if="trade.paymentSummary.escrowStatus !== 'NONE'"
                size="small"
                :type="trade.paymentSummary.escrowStatus === 'RELEASED' ? 'success'
                  : (trade.paymentSummary.escrowStatus === 'NEEDS_MANUAL' ? 'danger' : 'warning')"
              >
                {{ escrowLabel(trade.paymentSummary.escrowStatus) }}
              </el-tag>
            </div>
            <p v-if="trade.paymentSummary.escrowTip" class="pay-tip">{{ trade.paymentSummary.escrowTip }}</p>
            <p class="pay-tip">
              平台服务费预估 <b>&yen;{{ trade.paymentSummary.estimatedFee }}</b>（{{ trade.paymentSummary.feeRule }}）
            </p>

            <el-alert
              type="success"
              :closable="false"
              show-icon
              class="escrow-alert"
              title="买家付款进入平台担保（模拟），无需向卖家直接转账"
              :description="trade.paymentSummary.autoConfirmAt
                ? `款项由平台担保，交易完成后放款给卖家账户；若双方未在 ${trade.paymentSummary.autoConfirmAt.replace('T', ' ').slice(0, 16)} 前完成确认，系统将自动确认收货并放款。`
                : '款项由平台担保，交易完成后放款给卖家账户。'"
            />
            <el-alert
              v-if="trade.paymentSummary.pendingRefund"
              type="warning"
              :closable="false"
              show-icon
              class="escrow-alert"
              title="存在待处理的退款申请，超时自动确认已暂停"
              description="卖家同意后退款登记生效；卖家拒绝则退回担保状态，双方可继续协商或通过举报反馈。"
            />

            <div class="pay-subtitle">支付记录</div>
            <el-table v-if="trade.paymentSummary.payments.length" :data="trade.paymentSummary.payments" size="small">
              <el-table-column prop="payTypeLabel" label="类型" width="70" />
              <el-table-column prop="payChannelLabel" label="渠道" width="80" />
              <el-table-column label="金额" width="90">
                <template #default="{ row }">&yen;{{ row.amount }}</template>
              </el-table-column>
              <el-table-column label="状态" min-width="130">
                <template #default="{ row }">
                  <el-tag size="small" :type="paymentStatusTag(row.status)">
                    {{ paymentStatusLabel(row.status) }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="190">
                <template #default="{ row }">
                  <el-button
                    v-if="row.canRequestRefund"
                    link
                    type="warning"
                    @click="handleRequestRefund(row.id)"
                  >
                    申请退款
                  </el-button>
                  <el-button v-if="row.canReviewRefund" link type="success" @click="handleConfirmRefund(row.id)">
                    同意退款
                  </el-button>
                  <el-button v-if="row.canReviewRefund" link type="danger" @click="handleRejectRefund(row.id)">
                    拒绝
                  </el-button>
                </template>
              </el-table-column>
            </el-table>
            <el-text v-else type="info" size="small">还没有支付记录。</el-text>

            <div class="pay-actions">
              <el-button
                v-if="trade.canDeclarePayment && trade.role === 'BUYER'"
                type="primary"
                @click="openPayDialog"
              >
                登记支付
              </el-button>
              <span v-if="trade.canDeclarePayment" class="pay-hint">
                完成条件：已确认到账金额不少于成交价，且买卖双方都完成交付与收货确认
              </span>
            </div>
          </el-card>

          <el-card shadow="never" class="section-card">
            <template #header>
              <div class="pay-header">
                <span>退货协商</span>
                <el-tag size="small" :type="refundStatusTag(trade.returnNegotiation.status)">
                  {{ refundStatusLabel(trade.returnNegotiation.status) }}
                </el-tag>
              </div>
            </template>

            <el-alert
              v-if="trade.returnNegotiation.status === 'MEETING'"
              type="warning"
              :closable="false"
              show-icon
              class="escrow-alert"
              title="已到约定时间，请当面退还商品并线下结清退款"
              :description="`买家确认已退还：${trade.returnNegotiation.buyerConfirmed ? '已确认' : '未确认'}；卖家确认已收回：${trade.returnNegotiation.sellerConfirmed ? '已确认' : '未确认'}`"
            />
            <el-alert
              v-else-if="trade.returnNegotiation.status === 'NEEDS_MANUAL'"
              type="danger"
              :closable="false"
              show-icon
              class="escrow-alert"
              title="退货约定超时未确认，已转管理员处理"
              description="按平台规则不会自动退款，也不会自动放款，请联系管理员并保留沟通记录。"
            />
            <el-alert
              v-else-if="trade.returnNegotiation.status === 'COMPLETED'"
              type="success"
              :closable="false"
              show-icon
              class="escrow-alert"
              :title="`退货已完成，退款登记 ¥${trade.returnNegotiation.agreedAmount ?? 0}`"
              description="平台只登记退款结果，实际退款以双方当面结清为准。"
            />
            <p v-if="trade.returnNegotiation.agreedMeetAt" class="pay-tip">
              约定当面退还：{{ trade.returnNegotiation.agreedMeetAt.replace('T', ' ').slice(0, 16) }}
              <span v-if="trade.returnNegotiation.manualDeadline">
                （超过 {{ trade.returnNegotiation.manualDeadline.replace('T', ' ').slice(0, 16) }} 未双确认将转管理员）
              </span>
            </p>

            <div class="pay-subtitle">退货方案</div>
            <el-text v-if="trade.returnNegotiation.proposals.length === 0" type="info" size="small">
              还没有退货方案，可由任一方发起协商。
            </el-text>
            <div v-for="p in trade.returnNegotiation.proposals" :key="p.id" class="return-item">
              <div class="return-head">
                <span>{{ p.proposerNickname }}（{{ p.proposerIsBuyer ? '买家' : '卖家' }}）v{{ p.version }}</span>
                <el-tag size="small">{{ p.status }}</el-tag>
              </div>
              <div class="return-body">
                退款 &yen;{{ p.amount }} · {{ p.tradeDate }} {{ p.tradeTimeStart }} ·
                {{ p.locationName || p.locationText || '未定地点' }}
              </div>
              <div v-if="p.message" class="pay-tip">{{ p.message }}</div>
              <div
                v-if="p.status === 'PROPOSED' && (trade.role === 'BUYER' ? !p.proposerIsBuyer : p.proposerIsBuyer)"
                class="pay-actions"
              >
                <el-button size="small" type="success" @click="handleAcceptReturn(p.id)">接受</el-button>
                <el-button size="small" type="danger" @click="handleRejectReturn(p.id)">拒绝</el-button>
              </div>
            </div>

            <div class="pay-actions">
              <el-button
                v-if="trade.returnNegotiation.canPropose"
                type="primary"
                @click="openReturnDialog"
              >
                {{ trade.returnNegotiation.proposals.length ? '提出新方案' : '发起退货协商' }}
              </el-button>
              <el-button
                v-if="trade.returnNegotiation.canConfirm"
                type="warning"
                @click="handleConfirmReturn"
              >
                {{ trade.role === 'BUYER' ? '确认已退还' : '确认已收回' }}
              </el-button>
              <span class="pay-hint">
                校内当面交易，退货与购买一样走协商；平台只登记退款结果，实际退款由双方当面结清
              </span>
            </div>
          </el-card>

          <el-card shadow="never" class="section-card">
            <template #header><span>协商历史</span></template>
            <TradeTimeline :proposals="trade.proposals" :messages="trade.messages" />
          </el-card>

          <el-card shadow="never" class="section-card">
            <template #header><span>发送消息</span></template>
            <div class="message-input">
              <el-input v-model="messageInput" placeholder="输入消息..." @keyup.enter="handleSendMessage" />
              <el-button type="primary" @click="handleSendMessage" :loading="sendingMessage">发送</el-button>
            </div>
          </el-card>
        </div>

        <div class="side-col">
          <el-card shadow="never" class="section-card">
            <template #header><span>交易信息</span></template>
            <div class="info-row"><span class="label">成交价</span><span class="value price">{{ trade.finalPrice ? `¥${trade.finalPrice}` : '未确定' }}</span></div>
            <div class="info-row">
              <span class="label">买家</span>
              <router-link :to="`/users/${trade.buyerId}`" class="buyer-link">
                <el-avatar :size="22" :src="trade.buyerAvatar || undefined">
                  {{ trade.buyerNickname?.charAt(0) || '?' }}
                </el-avatar>
                <span class="value">{{ trade.buyerNickname }}</span>
              </router-link>
            </div>
            <div class="info-row"><span class="label">买家确认</span><span class="value">{{ trade.buyerConfirmed ? '已确认' : '未确认' }}</span></div>
            <div class="info-row"><span class="label">卖家确认</span><span class="value">{{ trade.sellerConfirmed ? '已确认' : '未确认' }}</span></div>
            <div class="info-row"><span class="label">创建时间</span><span class="value">{{ trade.createdAt }}</span></div>
          </el-card>

          <SellerRatingCard :seller="trade.seller" />

          <el-card shadow="never" class="section-card">
            <template #header><span>方案列表</span></template>
            <div class="proposal-list">
              <TradeProposalCard
                v-for="p in trade.proposals"
                :key="p.id"
                :proposal="p"
                :is-latest="p.id === latestProposalId"
              />
              <div v-if="trade.proposals.length === 0" class="empty-text">暂无方案</div>
            </div>
            <div v-if="latestProposalId && trade.role === 'SELLER' && trade.hasPendingProposalFromOther" class="proposal-actions">
              <el-button type="success" size="small" @click="handleAccept(latestProposalId!)">接受</el-button>
              <el-button type="danger" size="small" @click="handleReject(latestProposalId!)">拒绝</el-button>
            </div>
          </el-card>
        </div>
      </div>

      <el-dialog v-model="showProposalDialog" title="提出新方案" width="480px">
        <el-form label-width="80px">
          <el-form-item label="价格">
            <el-input-number v-model="proposalForm.price" :min="0" :precision="2" style="width: 100%" />
          </el-form-item>
          <el-form-item label="交易日期">
            <el-date-picker v-model="proposalForm.tradeDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
          <el-form-item label="开始时间">
            <el-time-picker v-model="proposalForm.tradeTimeStart" format="HH:mm" value-format="HH:mm:ss" style="width: 100%" />
          </el-form-item>
          <el-form-item label="结束时间">
            <el-time-picker v-model="proposalForm.tradeTimeEnd" format="HH:mm" value-format="HH:mm:ss" style="width: 100%" />
          </el-form-item>
          <el-form-item label="交易地点">
            <el-select v-model="proposalForm.campusLocationId" placeholder="选择校园交易点" clearable style="width: 100%; margin-bottom: 8px">
              <el-option
                v-for="loc in locations"
                :key="loc.id"
                :label="loc.area ? `${loc.campus} · ${loc.name}（${loc.area}）` : `${loc.campus} · ${loc.name}`"
                :value="loc.id"
              />
            </el-select>
            <el-input v-model="proposalForm.locationText" placeholder="或填写自定义地点" />
          </el-form-item>
          <el-form-item label="留言">
            <el-input v-model="proposalForm.message" type="textarea" :rows="3" />
          </el-form-item>
          <el-divider content-position="left">支付约定（可协商）</el-divider>
          <el-form-item label="支付渠道">
            <el-select v-model="proposalForm.payChannel" clearable placeholder="不约定则按默认" style="width: 100%">
              <el-option v-for="opt in payChannelOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="付款时机">
            <el-select v-model="proposalForm.payTiming" clearable placeholder="不约定则按默认" style="width: 100%">
              <el-option label="先付款后交付" value="PREPAY" />
              <el-option label="当面钱货两清" value="ON_SITE" />
              <el-option label="验货无误后付款" value="AFTER_INSPECT" />
            </el-select>
          </el-form-item>
          <el-form-item label="定金/订金">
            <el-input-number v-model="proposalForm.depositAmount" :min="0.01" :precision="2" style="width: 100%" />
            <el-text type="info" size="small">
              留空表示全款。定金有担保效力（适用定金罚则，不得超过标的额 20%），订金仅为预付款，两者法律效果不同。
            </el-text>
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showProposalDialog = false">取消</el-button>
          <el-button type="primary" @click="handleCreateProposal">提交</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="showRatingDialog" :title="trade.role === 'SELLER' ? '评价买家' : '评价卖家'" width="480px">
        <el-form label-width="100px">
          <el-form-item label="总体评分">
            <el-rate v-model="ratingForm.overallScore" />
          </el-form-item>
          <el-form-item v-if="trade.role === 'BUYER'" label="描述相符">
            <el-rate v-model="ratingForm.descriptionScore" />
          </el-form-item>
          <el-form-item label="沟通态度">
            <el-rate v-model="ratingForm.communicationScore" />
          </el-form-item>
          <el-form-item label="守时程度">
            <el-rate v-model="ratingForm.punctualityScore" />
          </el-form-item>
          <el-form-item label="评价内容">
            <el-input v-model="ratingForm.content" type="textarea" :rows="3" placeholder="可选" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showRatingDialog = false">取消</el-button>
          <el-button type="primary" @click="handleSubmitRating">提交评价</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="showReturnDialog" title="发起退货协商" width="520px">
        <el-alert
          type="info"
          :closable="false"
          show-icon
          title="退货同样走协商流程"
          description="退款金额可以小于成交价（部分退款）。对方接受后按约定时间当面退还，双方确认后退款登记生效。"
          class="pay-dialog-alert"
        />
        <el-form label-width="100px">
          <el-form-item label="退款金额">
            <el-input-number v-model="returnForm.price" :min="0.01" :precision="2" :step="10" />
            <span class="pay-hint">成交价 {{ trade?.paymentSummary?.payableAmount ?? '-' }} 元</span>
          </el-form-item>
          <el-form-item label="当面退还日期">
            <el-date-picker
              v-model="returnForm.tradeDate"
              type="date"
              value-format="YYYY-MM-DD"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="退还时间">
            <el-time-picker
              v-model="returnForm.tradeTimeStart"
              format="HH:mm"
              value-format="HH:mm:ss"
              placeholder="开始时间"
              style="width: 100%; margin-bottom: 8px"
            />
            <el-time-picker
              v-model="returnForm.tradeTimeEnd"
              format="HH:mm"
              value-format="HH:mm:ss"
              placeholder="结束时间（可选）"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="退还地点">
            <el-select
              v-model="returnForm.campusLocationId"
              placeholder="选择校园交易点"
              clearable
              style="width: 100%; margin-bottom: 8px"
            >
              <el-option
                v-for="loc in locations"
                :key="loc.id"
                :label="loc.area ? `${loc.campus} · ${loc.name}（${loc.area}）` : `${loc.campus} · ${loc.name}`"
                :value="loc.id"
              />
            </el-select>
            <el-input v-model="returnForm.locationText" placeholder="或填写自定义地点" />
          </el-form-item>
          <el-form-item label="退货说明">
            <el-input v-model="returnForm.message" type="textarea" :rows="3" placeholder="例如：屏幕有划痕，协商退 30 元" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showReturnDialog = false">取消</el-button>
          <el-button type="primary" @click="submitReturnProposal">提交方案</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="showPayDialog" title="登记支付" width="520px">
        <el-alert
          type="info"
          :closable="false"
          show-icon
          title="平台不代收资金"
          description="请先按约定完成转账或当面付款，再在这里登记。只有卖家点了「确认收款」，这笔金额才计入已到账。"
          class="pay-dialog-alert"
        />
        <el-form label-width="100px">
          <el-form-item label="支付类型">
            <el-select v-model="payForm.payType" style="width: 100%">
              <el-option
                v-for="opt in payTypeOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="支付渠道">
            <el-select v-model="payForm.payChannel" style="width: 100%">
              <el-option
                v-for="opt in payChannelOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="支付金额">
            <el-input-number v-model="payForm.amount" :min="0.01" :precision="2" :step="10" />
          </el-form-item>
          <el-form-item label="第三方单号">
            <el-input v-model="payForm.thirdPartyNo" maxlength="64" placeholder="选填，转账单号后几位" />
          </el-form-item>
          <el-form-item label="支付凭证">
            <el-upload
              :show-file-list="false"
              :http-request="handleVoucherUpload"
              accept="image/jpeg,image/png,image/webp"
            >
              <el-button size="small" :loading="voucherUploading">
                {{ payForm.voucherUrl ? '已上传，重新上传' : '上传截图' }}
              </el-button>
            </el-upload>
            <img v-if="payForm.voucherUrl" :src="payForm.voucherUrl" class="voucher-thumb" />
          </el-form-item>
          <el-form-item label="备注">
            <el-input v-model="payForm.remark" maxlength="255" placeholder="选填" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showPayDialog = false">取消</el-button>
          <el-button type="primary" :loading="declaring" @click="submitPayment">提交登记</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="showGlossary" title="定金 / 订金 / 全款 的区别" width="680px">
        <el-table :data="paymentGlossary" size="small" border>
          <el-table-column prop="name" label="类型" width="80" />
          <el-table-column prop="nature" label="法律性质" width="180" />
          <el-table-column prop="breach" label="违约后果" width="200" />
          <el-table-column prop="risk" label="风险提示" min-width="180" />
        </el-table>
        <p class="glossary-tip">
          定金适用《民法典》第586、587条的定金罚则：给付方违约无权要求返还，收受方违约应双倍返还；
          定金数额不得超过标的额的 20%，超过部分不产生定金效力，且定金合同自实际交付定金时成立。
          订金一般视为预付款，不适用定金罚则，交易未成时通常应当返还。
          全款交易流程最简单，但买方需承担"先付款后拿货"的风险，建议当面验货后再付款。
        </p>
        <p class="glossary-tip strong">
          平台仅记录支付信息，不代收、不保管、不垫付、不追偿。定金与订金争议请双方协商，必要时通过举报反馈。
        </p>
        <template #footer>
          <el-button type="primary" @click="showGlossary = false">知道了</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="aiSummaryVisible" title="AI 协商摘要" width="520px">
        <el-alert
          type="info"
          :closable="false"
          title="AI 只归纳本交易的方案与留言，可能遗漏细节，也不改变任何交易状态。"
        />
        <p class="ai-summary-text">{{ aiSummary }}</p>
        <template #footer>
          <el-button type="primary" @click="aiSummaryVisible = false">知道了</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="riskVisible" title="交易风险提示" width="580px">
        <el-alert
          type="warning"
          :closable="false"
          title="以下提示由后端规则与 AI 共同生成，仅供参考，不代表平台对交易的定性，也不构成交易安全保证。"
        />
        <p v-if="!riskAiUsed" class="risk-note">AI 分析暂不可用，当前仅展示规则判定结果。</p>
        <div v-if="riskTips.length" class="risk-list">
          <div v-for="(tip, index) in riskTips" :key="index" class="risk-item">
            <div class="risk-head">
              <el-tag size="small" :type="riskTagType(tip.level)">{{ riskLevelLabel(tip.level) }}</el-tag>
              <el-tag size="small" type="info" effect="plain">
                {{ tip.source === 'AI' ? 'AI 分析' : '规则判定' }}
              </el-tag>
              <strong class="risk-title">{{ tip.title }}</strong>
            </div>
            <p class="risk-detail">{{ tip.detail }}</p>
          </div>
        </div>
        <el-empty v-else description="暂无风险提示" :image-size="70" />
        <template #footer>
          <el-button type="primary" @click="riskVisible = false">知道了</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="scheduleVisible" title="AI 推荐时间与地点" width="620px">
        <el-alert
          type="info"
          :closable="false"
          title="AI 会根据你的可用时间、对方提过的时间地点以及平台校园交易点给出候选方案；采用后仍需你确认价格并提交，方案由双方协商确定。"
        />
        <el-form label-width="90px" class="schedule-form">
          <el-form-item label="我的可用时间">
            <el-input
              v-model="scheduleForm.availableTimes"
              placeholder="例如：周三 18:00 之后、周末全天"
              maxlength="200"
            />
          </el-form-item>
          <el-form-item label="地点偏好">
            <el-input
              v-model="scheduleForm.preferredLocation"
              placeholder="选填，例如：图书馆附近"
              maxlength="100"
            />
          </el-form-item>
        </el-form>
        <el-button type="primary" :loading="scheduleLoading" @click="handleSuggestSchedule">
          生成候选方案
        </el-button>

        <div v-if="scheduleOptions.length" class="schedule-list">
          <div v-for="(option, index) in scheduleOptions" :key="index" class="schedule-item">
            <div class="schedule-main">
              <strong>{{ option.tradeDate }} {{ option.tradeTimeStart }}</strong>
              <span class="schedule-location">{{ option.locationName }}</span>
            </div>
            <p class="schedule-reason">{{ option.reason }}</p>
            <el-button size="small" type="primary" plain @click="applyScheduleOption(option)">
              采用这个方案
            </el-button>
          </div>
        </div>
        <template #footer>
          <el-button @click="scheduleVisible = false">关闭</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="showUrgeDialog" title="加急提醒已发送" width="440px">
        <el-result
          icon="success"
          :title="urgeResult?.smsSent ? '已发送短信 + 站内通知' : '已发送站内通知'"
          :sub-title="urgeResult?.content"
        >
          <template #extra>
            <el-descriptions :column="1" border size="small" class="urge-detail">
              <el-descriptions-item label="提醒对象">
                {{ urgeResult?.targetNickname }}
              </el-descriptions-item>
              <el-descriptions-item label="通知渠道">
                <el-tag
                  v-if="urgeResult?.smsSent"
                  size="small"
                  type="success"
                  class="channel-tag"
                >
                  短信（模拟下发）
                </el-tag>
                <el-tag v-if="urgeResult?.inAppSent" size="small" class="channel-tag">
                  站内通知
                </el-tag>
              </el-descriptions-item>
              <el-descriptions-item v-if="urgeResult?.targetPhoneMasked" label="接收号码">
                {{ urgeResult.targetPhoneMasked }}
              </el-descriptions-item>
              <el-descriptions-item label="本交易累计加急">
                {{ urgeResult?.urgencyCount }} 次
              </el-descriptions-item>
              <el-descriptions-item label="可再次加急">
                {{ urgeResult?.cooldownMinutes }} 分钟后
              </el-descriptions-item>
            </el-descriptions>
            <p class="urge-tip">
              对方登录后会在顶栏「站内通知」里看到这条提醒，协商记录里也留有痕迹；
              短信通道为模拟实现，本项目不接真实短信网关。
            </p>
          </template>
        </el-result>
        <template #footer>
          <el-button type="primary" @click="showUrgeDialog = false">知道了</el-button>
        </template>
      </el-dialog>

      <!-- 交割码：明文只返回一次，提示卖家当面出示、不要外传 -->
      <el-dialog v-model="handoverCodeVisible" title="交割码（只显示这一次）" width="460px">
        <el-result icon="warning" title="请当面出示给买家核销">
          <template #sub-title>
            <span>{{ handoverCode?.notice }}</span>
          </template>
          <template #extra>
            <div class="handover-code-box">{{ handoverCode?.code }}</div>
            <p class="handover-code-meta">
              第 {{ handoverCode?.codeVersion }} 次生成 ·
              {{ handoverCode?.generatedAt?.replace('T', ' ').slice(0, 19) }}
            </p>
            <p class="handover-code-tip">
              关闭后无法再次查看。若怀疑码已外泄，可重新生成——旧码会立即失效。
            </p>
          </template>
        </el-result>
        <template #footer>
          <el-button type="primary" @click="handoverCodeVisible = false">我已当面出示</el-button>
        </template>
      </el-dialog>

      <!-- 买家核销交割码 -->
      <el-dialog v-model="redeemVisible" title="核销交割码" width="520px">
        <el-alert type="warning" :closable="false" show-icon class="handover-alert">
          <template #title>核销代表你已当面验货并收到商品</template>
          <p>
            核销后交易才可以完成。请确认已当面确认商品与描述一致再提交；
            核销记录会作为争议时的依据。
          </p>
        </el-alert>
        <el-form label-width="90px" class="redeem-form">
          <el-form-item label="交割码" required>
            <el-input
              v-model="redeemForm.code"
              placeholder="请输入卖家当面出示的 6 位数字码"
              maxlength="6"
            />
          </el-form-item>
          <el-form-item label="交接照片">
            <el-upload
              :show-file-list="false"
              :before-upload="() => false"
              :http-request="handleRedeemPhotoChange"
              accept="image/*"
            >
              <el-button size="small">上传现场照片（最多 3 张）</el-button>
            </el-upload>
            <div v-if="redeemPhotos.length" class="handover-photos">
              <el-image
                v-for="url in redeemPhotos"
                :key="url"
                :src="url"
                :preview-src-list="redeemPhotos"
                fit="cover"
                class="handover-photo"
              />
            </div>
          </el-form-item>
          <el-form-item label="备注">
            <el-input
              v-model="redeemForm.remark"
              type="textarea"
              :rows="2"
              maxlength="200"
              show-word-limit
              placeholder="可选，例如「已当面验货，屏幕有轻微划痕」"
            />
          </el-form-item>
          <el-form-item label="位置记录">
            <el-tag size="small" :type="redeemLocation ? 'success' : 'info'">
              {{ redeemLocation ? '已获取当前位置（作为旁证）' : '未获取定位，不影响核销' }}
            </el-tag>
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="redeemVisible = false">取消</el-button>
          <el-button type="primary" :loading="redeemLoading" @click="handleRedeemHandover">
            确认核销
          </el-button>
        </template>
      </el-dialog>
    </template>
  </div>
</template>

<style scoped>
.trade-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 24px;
}
.trade-header h2 {
  margin-bottom: 8px;
}
.header-actions {
  display: flex;
  gap: 8px;
}
.trade-layout {
  display: flex;
  gap: 24px;
}
.main-col {
  flex: 1;
  min-width: 0;
}
.side-col {
  width: 320px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.section-card {
  margin-bottom: 16px;
}
.product-info {
  display: flex;
  gap: 16px;
  align-items: center;
}
.product-img {
  width: 80px;
  height: 80px;
  object-fit: cover;
  border-radius: 8px;
}
.product-link {
  color: #409eff;
  text-decoration: none;
  font-size: 16px;
  font-weight: 500;
}
.product-meta {
  margin-top: 8px;
  display: flex;
  gap: 12px;
  font-size: 13px;
  color: #909399;
}
.info-row {
  display: flex;
  justify-content: space-between;
  padding: 8px 0;
  border-bottom: 1px solid #f5f7fa;
  font-size: 14px;
}
.info-row:last-child {
  border-bottom: none;
}
.label {
  color: #909399;
}
.buyer-link {
  display: flex;
  align-items: center;
  gap: 8px;
  text-decoration: none;
}
.buyer-link:hover .value {
  color: #409eff;
}
.value {
  color: #303133;
}
.price {
  color: #f56c6c;
  font-weight: 700;
}
.proposal-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.proposal-actions {
  display: flex;
  gap: 8px;
  margin-top: 12px;
}
.message-input {
  display: flex;
  gap: 8px;
}
.empty-text {
  text-align: center;
  color: #c0c4cc;
  padding: 20px;
}
@media (max-width: 768px) {
  .trade-layout {
    flex-direction: column;
  }
  .side-col {
    width: 100%;
  }
}
.urge-detail {
  text-align: left;
}
.urge-tip {
  margin-top: 12px;
  font-size: 12px;
  line-height: 1.6;
  color: #909399;
}
.channel-tag + .channel-tag {
  margin-left: 6px;
}
.pay-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.pay-progress {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.pay-amounts {
  display: flex;
  gap: 16px;
  flex-wrap: wrap;
  font-size: 13px;
  color: #606266;
}
.pay-amounts .ok {
  color: #67c23a;
}
.pay-amounts .warn {
  color: #e6a23c;
}
.pay-tip {
  margin-top: 8px;
  font-size: 12px;
  line-height: 1.6;
  color: #909399;
}
.pay-subtitle {
  margin: 14px 0 8px;
  font-size: 13px;
  font-weight: 600;
  color: #303133;
}
.pay-accounts {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.pay-account-row {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: #606266;
}
.account-no {
  font-family: Consolas, Menlo, monospace;
}
.account-name {
  color: #909399;
}
.revealed {
  margin-top: 8px;
}
.revealed-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-size: 13px;
}
.revealed-tip {
  margin-top: 4px;
  font-size: 12px;
  color: #909399;
}
.pay-actions {
  margin-top: 14px;
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.pay-hint {
  font-size: 12px;
  color: #909399;
}
.pay-dialog-alert {
  margin-bottom: 12px;
}
.voucher-thumb {
  width: 56px;
  height: 56px;
  object-fit: cover;
  border-radius: 4px;
  margin-left: 10px;
  vertical-align: middle;
}
.glossary-tip {
  margin-top: 12px;
  font-size: 12px;
  line-height: 1.7;
  color: #909399;
}
.glossary-tip.strong {
  color: #e6a23c;
}
.ai-summary-text {
  margin: 12px 0 0;
  font-size: 14px;
  line-height: 1.8;
  color: #606266;
  white-space: pre-wrap;
}
.risk-note {
  margin: 12px 0 0;
  font-size: 12px;
  color: #e6a23c;
}

/* ---- 当面交割验证 ---- */
.handover-header {
  display: flex;
  align-items: center;
  gap: 8px;
}
.handover-alert {
  margin-bottom: 12px;
}
.handover-alert p {
  margin: 4px 0 0;
  line-height: 1.7;
}
.handover-hint {
  margin: 0 0 12px;
  font-size: 13px;
  line-height: 1.7;
  color: #606266;
}
.handover-buttons {
  display: flex;
  gap: 8px;
}
.handover-photos {
  display: flex;
  gap: 8px;
  margin-top: 8px;
}
.handover-photo {
  width: 72px;
  height: 72px;
  border-radius: 4px;
  border: 1px solid #ebeef5;
}
.handover-code-box {
  margin: 8px 0;
  font-size: 40px;
  font-weight: 700;
  letter-spacing: 10px;
  font-family: 'Times New Roman', monospace;
  color: #303133;
}
.handover-code-meta {
  margin: 0;
  font-size: 12px;
  color: #909399;
}
.handover-code-tip {
  margin: 8px 0 0;
  font-size: 12px;
  color: #e6a23c;
}
.redeem-form {
  margin-top: 8px;
}
.risk-list {
  margin-top: 12px;
}
.risk-item {
  padding: 12px 0;
  border-bottom: 1px solid #f0f2f5;
}
.risk-item:last-child {
  border-bottom: none;
}
.risk-head {
  display: flex;
  align-items: center;
  gap: 8px;
}
.risk-title {
  font-size: 14px;
  color: #303133;
}
.risk-detail {
  margin: 6px 0 0;
  font-size: 13px;
  line-height: 1.7;
  color: #606266;
}
.schedule-form {
  margin-top: 16px;
}
.schedule-list {
  margin-top: 16px;
}
.schedule-item {
  padding: 12px 0;
  border-top: 1px solid #f0f2f5;
}
.schedule-main {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 14px;
  color: #303133;
}
.schedule-location {
  color: #409eff;
}
.schedule-reason {
  margin: 6px 0 8px;
  font-size: 13px;
  line-height: 1.7;
  color: #909399;
}
.escrow-alert {
  margin-top: 12px;
}
.return-item {
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 10px 12px;
  margin-bottom: 8px;
}
.return-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
  color: #303133;
  margin-bottom: 4px;
}
.return-body {
  font-size: 13px;
  color: #606266;
}
</style>
