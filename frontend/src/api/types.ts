/**
 * 与后端 VO / DTO 一一对应的类型定义。
 * 字段名必须和 com.example.campus.vo 下的类保持一致，改动需两边同步。
 */

// ---------------- 枚举取值 ----------------

/** 商品状态 */
export type ProductStatus =
  | 'DRAFT'
  | 'PENDING'
  | 'ON_SALE'
  | 'RESERVED'
  | 'SOLD'
  | 'OFF_SHELF'
  | 'REJECTED'

/** 交易状态 */
export type TradeStatus =
  | 'PENDING_CONFIRM'
  | 'NEGOTIATING'
  | 'RESERVED'
  | 'MEETING'
  | 'COMPLETED'
  | 'CANCELLED'
  | 'EXPIRED'
  | 'REJECTED'

/** 交易方案状态 */
export type ProposalStatus = 'PROPOSED' | 'ACCEPTED' | 'REJECTED' | 'SUPERSEDED' | 'CANCELLED'

/** 预约状态 */
export type AppointmentStatus = 'PENDING' | 'CONFIRMED' | 'CANCELLED' | 'EXPIRED' | 'COMPLETED'

/** 消息类型 */
export type TradeMessageType = 'TEXT' | 'PROPOSAL' | 'SYSTEM'

/** 当前用户在这笔交易中的身份 */
export type TradeRole = 'BUYER' | 'SELLER'

/** SRS 7.1 规定的六个成色档位，需与后端 ProductSaveRequest 的白名单同步 */
export const PRODUCT_CONDITIONS = [
  '全新',
  '99新',
  '95新',
  '9成新',
  '8成新',
  '7成新及以下',
] as const

// ---------------- 参考数据 ----------------

export interface Category {
  id: number
  name: string
  sort: number
  status: number
  createdAt: string
  updatedAt: string
}

export interface CampusTradeLocation {
  id: number
  campus: string
  area: string | null
  name: string
  description: string | null
  sort: number
  status: number
}

// ---------------- 商品 ----------------

export interface ProductListVO {
  id: number
  title: string
  price: number
  condition: string
  negotiable: number
  coverImage: string | null
  categoryId: number
  categoryName: string | null
  sellerId: number
  sellerNickname: string | null
  status: ProductStatus
  viewCount: number
  createdAt: string
}

export interface SellerCreditVO {
  sellerId: number
  nickname: string | null
  avatar: string | null
  avgScore: number
  ratingCount: number
  completedTrades: number
  goodRate: number
}

export interface ProductDetailVO {
  id: number
  title: string
  description: string | null
  price: number
  condition: string
  usageDuration: string | null
  defectDescription: string | null
  accessoryDescription: string | null
  originalPackage: number
  negotiable: number
  campusId: number | null
  locationText: string | null
  status: ProductStatus
  rejectReason: string | null
  /** 审核退回时的修改意见，与 rejectReason 一样只对商品作者与管理员可见 */
  rejectAdvice: string | null
  viewCount: number
  createdAt: string
  categoryId: number
  categoryName: string | null
  images: string[]
  seller: SellerCreditVO
  favorited: boolean
  ownedByCurrentUser: boolean
}

/**
 * 管理端商品详情（SRS 24）。在买家侧详情之上补齐审核判断所需的信息：
 * 卖家账号与信用、分类/交易点是否可用、该商品的交易与举报记录。
 */
export interface AdminProductDetailVO extends ProductDetailVO {
  updatedAt: string | null
  /** 分类状态: 1=启用, 0=停用 */
  categoryStatus: number | null
  /** 校园交易点文案，如「东校区 · 图书馆门口（教学区）」 */
  campusName: string | null
  campusStatus: number | null
  sellerAccount: AdminUserVO | null
  sellerOnSaleCount: number
  sellerPendingCount: number
  sellerRejectedCount: number
  productTradeCount: number
  reportCount: number
  /** 不为 0 时应先核实举报再决定是否放行 */
  pendingReportCount: number
  reports: AdminReportVO[]
}

export interface ProductQuery {
  keyword?: string
  categoryId?: number
  minPrice?: number
  maxPrice?: number
  condition?: string
  status?: ProductStatus | ''
  sellerId?: number
  /** 后端白名单只认这三个，未知值回落到最新优先 */
  sortBy?: 'created_at' | 'price' | 'view_count'
  sortOrder?: 'asc' | 'desc'
  current?: number
  size?: number
}

export interface ProductSaveRequest {
  title: string
  categoryId: number | null
  price: number | null
  condition: string
  usageDuration?: string
  description?: string
  defectDescription?: string
  accessoryDescription?: string
  originalPackage?: number
  negotiable?: number
  campusId?: number | null
  locationText?: string
  imageUrls?: string[]
}

export interface ProductAuditRequest {
  approved: boolean
  /** 退回理由，approved=false 时必填 */
  rejectReason?: string
  /** 修改意见，approved=false 时必填 */
  rejectAdvice?: string
}

/** AI 商品描述优化入参，对应后端 AiDescriptionRequest */
export interface AiDescriptionRequest {
  title: string
  categoryName?: string | null
  condition?: string | null
  usageDuration?: string | null
  description?: string | null
  defectDescription?: string | null
  accessoryDescription?: string | null
}

/**
 * AI 图片识别出的商品信息草稿，对应后端 ProductDraftSuggestionVO。
 * 值为 null 表示照片里看不出来，会同时出现在 uncertainFields 里，不会被自动填进表单。
 */
export interface ProductDraftSuggestionVO {
  title: string | null
  categoryId: number | null
  categoryName: string | null
  condition: string | null
  usageDuration: string | null
  description: string | null
  defectDescription: string | null
  accessoryDescription: string | null
  uncertainFields: string[]
}

/** 一条交易风险提示（后端 RiskTipVO） */
export interface RiskTipVO {
  level: 'HIGH' | 'MEDIUM' | 'INFO'
  title: string
  detail: string
  /** RULE=后端规则判定，AI=模型分析 */
  source: 'RULE' | 'AI'
}

/** 风险提示结果；aiUsed=false 表示这次只有规则提示（AI 未启用或调用失败） */
export interface TradeRiskTipsVO {
  aiUsed: boolean
  tips: RiskTipVO[]
}

/**
 * 管理端商品 AI 预审结果（后端 ProductReviewVO）。
 * 只给出需要人工核实的点，不含通过/退回结论。
 */
export interface ProductReviewVO {
  riskLevel: 'HIGH' | 'MEDIUM' | 'LOW'
  summary: string
  points: RiskTipVO[]
}

/** AI 时间/地点推荐入参（后端 AiScheduleRequest） */
export interface AiScheduleRequest {
  availableTimes: string
  preferredLocation?: string | null
}

/** 一条候选面交方案（后端 ScheduleSuggestionVO） */
export interface ScheduleSuggestionVO {
  tradeDate: string
  tradeTimeStart: string
  locationId: number
  locationName: string
  reason: string
}

/** 价格参考入参：详情页传 productId，发布/编辑页传标题、分类、成色 */
export interface PriceReferenceRequest {
  productId?: number | null
  title?: string | null
  categoryId?: number | null
  condition?: string | null
}

/** 多平台检索到的一条价格线索 */
export interface WebPriceItemVO {
  title: string
  price: number | null
  site: string
  url: string
  snippet: string
}

/** AI 价格参考（后端 PriceReferenceVO） */
export interface PriceReferenceVO {
  platformMin: number | null
  platformMax: number | null
  platformMedian: number | null
  /** 参与统计的样本数（剔除离群值之后） */
  platformSampleSize: number
  /** 命中的同类商品数（剔除离群值之前），展示「同类商品 N 件」用这个 */
  platformMatchedCount: number
  /** 被 IQR 法剔除的离群价个数 */
  platformRemovedOutliers: number
  /** 是否因该成色样本不足而放宽到同类目全部商品 */
  platformConditionRelaxed: boolean
  platformBasis: string | null
  webItems: WebPriceItemVO[]
  webSearchUsed: boolean
  webSearchHint: string | null
  summary: string | null
  disclaimer: string
}

// ---------------- 交易协商 ----------------

export interface ProposalVO {
  id: number
  tradeId: number
  proposerId: number
  proposerNickname: string | null
  proposerIsBuyer: boolean
  price: number
  campusLocationId: number | null
  locationName: string | null
  locationText: string | null
  tradeDate: string
  tradeTimeStart: string
  tradeTimeEnd: string | null
  message: string | null
  status: ProposalStatus
  version: number
  createdAt: string
  /** 方案里约定的支付渠道与文案（可空，表示未约定） */
  payChannel: string | null
  payChannelLabel: string | null
  payTiming: string | null
  payTimingLabel: string | null
  /** 定金或订金金额，null 表示全款 */
  depositAmount: number | null
}

export interface TradeMessageVO {
  id: number
  senderId: number | null
  senderNickname: string | null
  messageType: TradeMessageType
  content: string | null
  relatedProposalId: number | null
  createdAt: string
}

export interface AppointmentVO {
  id: number
  tradeId: number
  campus: string | null
  area: string | null
  locationName: string | null
  locationText: string | null
  tradeDate: string
  startTime: string
  endTime: string | null
  status: AppointmentStatus
}

export interface TradeListVO {
  id: number
  tradeNo: string
  productId: number
  productTitle: string | null
  productImage: string | null
  /** 成交价快照；尚未达成一致时是最新一轮提议价 */
  price: number | null
  status: TradeStatus
  role: TradeRole
  counterpartyNickname: string | null
  appointmentDate: string | null
  appointmentLocation: string | null
  createdAt: string
}

export interface TradeDetailVO {
  id: number
  tradeNo: string
  status: TradeStatus
  finalPrice: number | null
  currentProposalId: number | null
  expireAt: string | null
  createdAt: string
  role: TradeRole
  productId: number
  productTitle: string | null
  productPrice: number | null
  productCondition: string | null
  productImage: string | null
  buyerId: number
  buyerNickname: string | null
  buyerAvatar: string | null
  seller: SellerCreditVO
  buyerConfirmed: number
  buyerConfirmedAt: string | null
  sellerConfirmed: number
  sellerConfirmedAt: string | null
  proposals: ProposalVO[]
  messages: TradeMessageVO[]
  appointment: AppointmentVO | null
  rating: RatingVO | null
  canPropose: boolean
  canCancel: boolean
  canConfirm: boolean
  canRate: boolean
  hasPendingProposalFromOther: boolean
  /** 能否加急提醒对方（交易未结束即可，冷却中仍为 true） */
  canUrge: boolean
  /** 加急冷却结束时间；不在冷却期时为 null */
  nextUrgeAllowedAt: string | null
  /** 单次加急的冷却时长（分钟） */
  urgeCooldownMinutes: number
  /** 支付与担保汇总 */
  paymentSummary: TradePaymentSummaryVO
  /** 卖家收款方式（脱敏）；仅该笔交易的买家可见，其他角色为空数组 */
  sellerPaymentAccounts: PaymentAccountVO[]
  /** 当前用户此刻能否登记支付 */
  canDeclarePayment: boolean
  /** 退货协商：交易完成后可发起，走与购买一致的多轮协商 + 当面退还双确认 */
  returnNegotiation: ReturnNegotiationVO
  /**
   * 当面交割验证：卖家出码、买家当面核销。
   * 这是交易完成的硬门槛——没有已核销的记录时，即使双方都点了确认也不允许完成。
   * 无记录时为 null。
   */
  handover: HandoverVO | null
  /** 当前用户此刻能否确认（要求已达成预约、本人未确认、且交割已核销） */
  canConfirmNow: boolean
  /** 交割未核销时的提示文案，用于解释确认按钮为何不可点 */
  confirmBlockedReason: string | null
}

/** 交割验证状态，与后端 HandoverStatus 同步 */
export type HandoverStatus = 'ISSUED' | 'REDEEMED' | 'CANCELLED'

/**
 * 当面交割验证信息。
 * 注意：交割码明文**不在**这里返回——它只在出码接口的响应里出现一次，
 * 平台不提供任何查询明文码的接口。
 */
export interface HandoverVO {
  id: number
  tradeId: number
  status: HandoverStatus
  codeVersion: number
  generatedAt: string
  redeemedAt: string | null
  redeemedByNickname: string | null
  /** 是否记录了核销位置（经纬度只用于后台交叉验证，不回显精确数值） */
  locationCaptured: boolean
  photoUrls: string[]
  buyerRemark: string | null
  /** 当前用户（卖家）能否出码 / 重新出码 */
  canIssueCode: boolean
  /** 当前用户（买家）能否核销 */
  canRedeem: boolean
  /** 交割是否已成立——交易完成的硬门槛 */
  verified: boolean
}

/** 出码响应：code 是明文唯一一次返回的地方 */
export interface HandoverCodeVO {
  code: string
  codeVersion: number
  generatedAt: string
  notice: string
}

/** 买家核销交割码 */
export interface HandoverRedeemRequest {
  code: string
  latitude?: number | null
  longitude?: number | null
  photoUrls?: string[]
  remark?: string | null
}

/** 退货协商状态，与后端 RefundStatus 同步 */
export type RefundStatus =
  | 'NEGOTIATING'
  | 'AGREED'
  | 'MEETING'
  | 'COMPLETED'
  | 'NEEDS_MANUAL'
  | 'REJECTED'

/** 管理员裁决结论 */
export type DisputeConclusion = 'REFUND_APPROVED' | 'REFUND_REJECTED' | 'BACK_TO_NEGOTIATION'

/** 裁决时可选附加处置（交易已完成，因此不提供强制关闭交易） */
export type DisputeExtraAction = 'NONE' | 'DISABLE_BUYER' | 'DISABLE_SELLER'

export interface RefundResolutionRequest {
  conclusion: DisputeConclusion
  /** 判定退款成立时可下调金额（支持部分退款裁定） */
  refundAmount?: number | null
  reason: string
  extraAction?: DisputeExtraAction | null
}

export interface DisputeResolutionVO {
  id: number
  conclusion: DisputeConclusion
  refundAmount: number | null
  reason: string
  extraAction: DisputeExtraAction | null
  refundStatusBefore: RefundStatus | null
  refundStatusAfter: RefundStatus | null
  handlerId: number
  handlerNickname: string | null
  createdAt: string
}

/** 管理端争议详情（证据包） */
export interface AdminDisputeDetailVO {
  tradeId: number
  tradeNo: string
  tradeStatus: TradeStatus
  refundStatus: RefundStatus | null
  refundAmount: number | null
  finalPrice: number | null
  buyerId: number
  buyerNickname: string | null
  sellerId: number
  sellerNickname: string | null
  buyerConfirmed: boolean
  sellerConfirmed: boolean
  agreedMeetAt: string | null
  manualDeadline: string | null
  returnProposals: ReturnProposalVO[]
  payments: TradePaymentVO[]
  messages: TradeMessageVO[]
  resolutions: DisputeResolutionVO[]
  /**
   * 当面交割验证记录：本证据包里**唯一来自"事件"而非"陈述"**的材料。
   * 卖家从未出码 → 连交付主张都没行使过；出了码但未核销 → 看不出交付发生；
   * 已核销 → 存在一条只有双方当面才可能产生的记录。null 表示从未出码。
   */
  handover: HandoverVO | null
  /** 卖家累计未履约次数（被裁定退款成立且交割从未核销） */
  sellerNoShowCount: number | null
  /** 买家累计未履约次数 */
  buyerNoShowCount: number | null
  /** 卖家累计争议败诉次数 */
  sellerDisputeLostCount: number | null
  /** 买家累计争议败诉次数 */
  buyerDisputeLostCount: number | null
}

/** 一轮退货方案：退款金额（可部分退款）+ 当面退还的时间地点 */
export interface ReturnProposalVO {
  id: number
  proposerId: number
  proposerNickname: string | null
  proposerIsBuyer: boolean
  amount: number
  tradeDate: string
  tradeTimeStart: string
  tradeTimeEnd: string | null
  campusLocationId: number | null
  locationName: string | null
  locationText: string | null
  message: string | null
  status: ProposalStatus
  version: number
  createdAt: string
}

export interface ReturnNegotiationVO {
  status: RefundStatus | null
  /** 协商一致的退款金额（可为部分退款） */
  agreedAmount: number | null
  agreedMeetAt: string | null
  /** 超过该时间仍未双确认则转管理员处理 */
  manualDeadline: string | null
  buyerConfirmed: boolean
  sellerConfirmed: boolean
  canPropose: boolean
  canConfirm: boolean
  hasPendingProposalFromOther: boolean
  proposals: ReturnProposalVO[]
}

/** 支付渠道，与后端 PaymentChannel 同步 */
export type PaymentChannel = 'ALIPAY' | 'WECHAT' | 'BANK' | 'OTHER'

/** 支付类型：定金/订金法律效果不同，平台只做记录与提示 */
export type PaymentType = 'EARNEST' | 'DEPOSIT' | 'BALANCE' | 'FULL' | 'OTHER'

/** 付款登记后即进入担保（模拟支付网关确认）；本项目不接受现金交易 */
export type PaymentStatus =
  | 'DECLARED'
  | 'ESCROWED'
  | 'CONFIRMED'
  | 'REFUND_REQUESTED'
  | 'REFUNDED'
  | 'RELEASED'

export interface PaymentAccountVO {
  id: number
  channel: PaymentChannel
  channelLabel: string
  accountNoMasked: string
  accountName: string
  isDefault: boolean
  status: number
  createdAt: string
}

export interface PaymentAccountSaveRequest {
  channel: PaymentChannel
  accountNo: string
  accountName: string
  isDefault?: boolean
}

export interface PaymentAccountRevealVO {
  id: number
  channel: PaymentChannel
  channelLabel: string
  /** 完整账号，仅在交易内按需获取且会留痕 */
  accountNo: string
  accountName: string
  viewedAt: string
}

export interface TradePaymentVO {
  id: number
  payerId: number
  payerNickname: string | null
  payeeId: number
  payeeNickname: string | null
  payType: PaymentType
  payTypeLabel: string
  payChannel: PaymentChannel
  payChannelLabel: string
  amount: number
  thirdPartyNo: string | null
  voucherUrl: string | null
  remark: string | null
  status: PaymentStatus
  declaredAt: string
  confirmedAt: string | null
  refundRequestedAt: string | null
  refundReason: string | null
  refundRejectedAt: string | null
  refundRejectedReason: string | null
  refundedAt: string | null
  canRequestRefund: boolean
  /** 卖家可对退款申请做同意或拒绝 */
  canReviewRefund: boolean
}

export interface TradePaymentCreateRequest {
  payType: PaymentType
  payChannel: PaymentChannel
  amount: number
  thirdPartyNo?: string
  voucherUrl?: string
  remark?: string
}

/** 支付与担保汇总：完成判定＝已确认支付合计 ≥ 成交价，且双方完成交付/收货确认 */
export interface TradePaymentSummaryVO {
  payableAmount: number | null
  confirmedAmount: number
  declaredAmount: number
  outstandingAmount: number | null
  paymentSatisfied: boolean
  /** NONE / IN_ESCROW / RELEASED / NEEDS_MANUAL */
  escrowStatus: string
  escrowTip: string | null
  cashOnly: boolean
  estimatedFee: number
  feeRule: string
  /** 超时自动确认收货截止时间（面交 3 天） */
  autoConfirmAt: string | null
  /** 是否有待卖家处理的退款申请（有则暂停自动确认） */
  pendingRefund: boolean
  payments: TradePaymentVO[]
}

/**
 * 加急提醒结果。
 * 短信是模拟下发；站内通知不依赖手机号，始终发送，
 * 因此有手机号时是"短信 + 站内"双通道。
 */
export interface TradeUrgencyVO {
  tradeId: number
  smsSent: boolean
  inAppSent: boolean
  targetNickname: string
  targetPhoneMasked: string | null
  content: string
  urgencyCount: number
  nextAllowedAt: string
  cooldownMinutes: number
}

/** 站内通知（顶栏铃铛） */
export interface NotificationVO {
  id: number
  type: string
  title: string
  content: string | null
  bizType: string | null
  bizId: number | null
  read: boolean
  readAt: string | null
  createdAt: string
}

/** 后端 ProposalCreateRequest。时间需为 HH:mm:ss，日期为 yyyy-MM-dd */
export interface ProposalCreateRequest {
  price: number | null
  campusLocationId?: number | null
  locationText?: string
  tradeDate: string
  tradeTimeStart: string
  tradeTimeEnd?: string | null
  message?: string
  /** 支付约定：渠道、付款时机、定金金额（留空表示全款） */
  payChannel?: PaymentChannel | null
  payTiming?: 'PREPAY' | 'ON_SITE' | 'AFTER_INSPECT' | null
  depositAmount?: number | null
}

export interface TradeCreateRequest {
  productId: number
  proposal: ProposalCreateRequest
}

// ---------------- 评价 ----------------

export interface RatingVO {
  id: number
  tradeId: number
  sellerId: number
  buyerId: number
  raterRole: 'BUYER' | 'SELLER'
  buyerNickname: string | null
  buyerAvatar: string | null
  sellerNickname: string | null
  sellerAvatar: string | null
  overallScore: number
  descriptionScore: number | null
  communicationScore: number
  punctualityScore: number
  content: string | null
  createdAt: string
}

export interface RatingCreateRequest {
  overallScore: number
  descriptionScore?: number | null
  communicationScore: number
  punctualityScore: number
  content?: string
}

// ---------------- 举报 ----------------

export type ReportType = 'PRODUCT' | 'RATING' | 'TRADE'

export interface ReportCreateRequest {
  reportType: ReportType
  productId?: number
  tradeId?: number
  ratingId?: number
  reason: string
  description?: string
}

// ---------------- 管理端 ----------------

export interface AdminStatsVO {
  userCount: number
  productCount: number
  onSaleCount: number
  pendingProductCount: number
  categoryCount: number
  completedTradeCount: number
  ongoingTradeCount: number
  pendingReportCount: number
  ratingCount: number
  /** 平台已结算服务费合计（元） */
  settledFeeAmount: number
  /** 平台待结算服务费合计（元） */
  pendingFeeAmount: number
  /** 待管理员处理的争议数 */
  pendingDisputeCount: number
  /** 已结束交易数（完成/取消/过期/被拒绝），成功率的分母 */
  finishedTradeCount: number
  /** 交易成功率（%），已完成 / 已结束 */
  successRate: number
  categoryDistribution: CategoryProductStatVO[]
  dailyTradeCounts: DailyCountStatVO[]
  /** 近 14 天每日新增商品数 */
  dailyProductCounts: DailyCountStatVO[]
  /** 近 14 天每日新增注册用户数（用户增长趋势） */
  dailyUserCounts: DailyCountStatVO[]
}

export interface CategoryProductStatVO {
  categoryId: number
  categoryName: string
  productCount: number
}

/** 每日计数序列（交易量 / 新增商品 / 新增用户三条曲线共用） */
export interface DailyCountStatVO {
  /** 形如 2026-09-15 */
  date: string
  count: number
}

/** 举报单状态，对应后端 ReportStatus */
export type ReportStatus = 'PENDING' | 'PROCESSING' | 'REJECTED' | 'RESOLVED'

/** 管理员处理举报时的处置动作，对应后端 ReportHandleAction */
export type ReportHandleAction =
  | 'NONE'
  | 'OFF_SHELF_PRODUCT'
  | 'DISABLE_USER'
  | 'CANCEL_TRADE'
  | 'MARK_RATING_VIOLATION'

export interface AdminUserVO {
  id: number
  username: string
  nickname: string
  avatar: string | null
  phone: string | null
  role: 'USER' | 'ADMIN'
  /** 1=启用, 0=禁用 */
  status: number
  createdAt: string
}

export interface AdminUserQuery {
  keyword?: string
  role?: 'USER' | 'ADMIN' | ''
  status?: number | ''
  current?: number
  size?: number
}

export interface CategorySaveRequest {
  name: string
  sort?: number | null
}

export interface LocationSaveRequest {
  campus: string
  area?: string | null
  name: string
  description?: string | null
  sort?: number | null
}

export interface StatusUpdateRequest {
  status: number
}

export interface AdminTradeVO {
  id: number
  tradeNo: string
  status: TradeStatus
  /** 退货协商状态；NEEDS_MANUAL 表示需管理员处理 */
  refundStatus: RefundStatus | null
  productId: number
  productTitle: string | null
  buyerNickname: string | null
  sellerNickname: string | null
  /** 已成交为成交价快照，协商中为最新一轮报价 */
  price: number | null
  appointmentDate: string | null
  appointmentLocation: string | null
  createdAt: string
}

export interface AdminTradeQuery {
  status?: TradeStatus | ''
  /** 传 NEEDS_MANUAL 只看待管理员处理的退货争议 */
  refundStatus?: RefundStatus | ''
  keyword?: string
  current?: number
  size?: number
}

export interface AdminReportVO {
  id: number
  reportType: ReportType
  status: ReportStatus
  reason: string
  description: string | null
  reporterId: number
  reporterNickname: string | null
  productId: number | null
  productTitle: string | null
  tradeId: number | null
  tradeNo: string | null
  ratingId: number | null
  handlerId: number | null
  handlerNickname: string | null
  handleResult: string | null
  handledAt: string | null
  createdAt: string
  /**
   * 被举报人：举报表只记被举报「对象」，这里由后端按类型反推
   * （商品→卖家、评价→被评价人、交易→举报人的对手方）。
   */
  targetUserId: number | null
  targetNickname: string | null
  /**
   * 该被举报人**在本平台累计被举报的次数**（含本条）。
   * 单次举报证明不了什么，但"同一个人反复被举报"是可用的模式证据——
   * 这是识别惯犯的关键信号，原先管理员只能自己翻历史举报。
   */
  targetReportedCount: number | null
}

export interface AdminReportQuery {
  status?: ReportStatus | ''
  reportType?: ReportType | ''
  current?: number
  size?: number
}

/** 管理端评价列表行（后端 AdminRatingVO） */
export interface AdminRatingVO {
  id: number
  tradeId: number | null
  tradeNo: string | null
  /** BUYER=买家评卖家，SELLER=卖家评买家 */
  raterRole: 'BUYER' | 'SELLER'
  raterNickname: string | null
  targetNickname: string | null
  sellerId: number | null
  buyerId: number | null
  overallScore: number | null
  descriptionScore: number | null
  communicationScore: number | null
  punctualityScore: number | null
  content: string | null
  /** 1=正常, 0=已判定违规（不计入信用聚合） */
  status: number
  createdAt: string
}

export interface AdminRatingQuery {
  status?: number | ''
  keyword?: string
  current?: number
  size?: number
}

export interface ReportHandleRequest {
  /** true=举报成立，false=驳回 */
  upheld: boolean
  action?: ReportHandleAction
  handleResult?: string
}
