# CampusTrade 校园二手交易平台 — 接口文档 v1.0

对应计划书「阶段 17 交付物 · 接口文档」，与 SRS 34「API 需求概览」配套使用。
本文档由实际代码盘点得出，字段与约束均与 `backend/src/main/java/com/example/campus` 下的 DTO / VO 一致。

---

## 1. 通用约定

### 1.1 地址与协议

| 项 | 说明 |
| --- | --- |
| 后端地址 | `http://localhost:8080` |
| 接口前缀 | 业务接口统一以 `/api` 开头 |
| 前端调用 | 开发环境经 Vite 代理 `/api` 与 `/uploads` 到后端，前端不硬编码后端地址 |
| 请求体 | `application/json; charset=utf-8`（文件上传除外） |
| 时间格式 | 日期 `yyyy-MM-dd`，时间 `HH:mm:ss`，时间戳 `yyyy-MM-ddTHH:mm:ss` |

### 1.2 统一返回结构

所有接口返回同一结构（`com.example.campus.common.Result`）：

```json
{ "code": 200, "message": "success", "data": {} }
```

| 字段 | 说明 |
| --- | --- |
| `code` | 业务状态码，与 HTTP 状态码保持一致 |
| `message` | 提示文案，失败时直接展示给用户 |
| `data` | 业务数据，无返回值时为 `null` |

分页接口的 `data` 为（`PageResult`）：

```json
{ "records": [], "total": 0, "current": 1, "size": 10 }
```

分页参数 `current`（默认 1）与 `size`（默认 10，列表类默认 12）由服务端做上下限归一化。

### 1.3 认证与权限

- 认证方式：请求头 `Authorization: Bearer <JWT>`，token 由登录接口签发，有效期默认 24 小时
- 服务端每次请求都会回查用户状态，账号被禁用后已签发的 token 立即失效
- 未登录访问受保护接口：HTTP 401 `未登录或登录已过期`
- 已登录但角色不足（非管理员访问 `/api/admin/**`）：HTTP 403 `没有权限访问`
- 资源归属校验全部在后端完成，前端隐藏按钮不作为授权依据

游客（未登录）**可以**访问的接口：商品列表与详情、分类、校园交易点、卖家信用与评价列表。
其余接口均需登录；`/api/admin/**` 另需 `ADMIN` 角色。

### 1.4 限流规则

按「客户端 IP + 规则」计数，窗口 60 秒，超限返回 HTTP 429 与 `Retry-After: 60`：

| 接口 | 上限 |
| --- | ---: |
| `POST /api/auth/login` | 10 次 |
| `POST /api/auth/register` | 5 次 |
| `POST /api/products` | 20 次 |
| `POST /api/trades` | 30 次 |
| `POST /api/reports` | 10 次 |
| `POST /api/ai/product-images` | 5 次 |
| 其它 `POST /api/ai/**` | 共 10 次 |

浏览类接口不限流；登录另有防爆破：同一账号 15 分钟内连续失败 5 次锁定 10 分钟。

### 1.5 常用错误码

| code | 场景 |
| --- | --- |
| 200 | 成功 |
| 400 | 参数校验失败或业务规则不满足，`message` 可直接展示 |
| 401 | 未登录或登录已过期 |
| 403 | 无权限（角色不足或非资源归属人） |
| 429 | 触发限流或登录失败次数过多 |
| 503 | AI 辅助不可用（未配置 Key / 上游异常），不影响正常业务流程 |

---

## 2. 用户与认证 `/api/auth`、`/api/users`

| 方法 | 路径 | 权限 | 请求 | 响应 |
| --- | --- | --- | --- | --- |
| POST | `/api/auth/register` | 游客 | `RegisterRequest` | `null` |
| POST | `/api/auth/login` | 游客 | `LoginRequest` | `LoginResponse` |
| GET | `/api/auth/me` | 登录 | — | `UserInfo` |
| POST | `/api/auth/logout` | 游客 | — | `null` |
| PUT | `/api/users/me` | 登录 | `ProfileUpdateRequest` | `null` |
| PUT | `/api/users/me/password` | 登录 | `PasswordUpdateRequest` | `null` |
| GET | `/api/users/{id}/credit` | 游客 | — | `SellerCreditVO` |
| GET | `/api/users/{id}/ratings` | 游客 | `current`、`size` | `PageResult<RatingVO>` |

**RegisterRequest**：`username`（3~50，仅字母数字下划线）、`password`（6~32）、`nickname`（≤50）、`phone`（`^$|^1[3-9]\d{9}$`，可空）
**LoginRequest**：`username`、`password`
**LoginResponse**：`token`、`userId`、`username`、`nickname`、`role`、`avatar`
**ProfileUpdateRequest**：`nickname`（≤50）、`avatar`（≤255）、`phone`（可空）
**PasswordUpdateRequest**：`oldPassword`、`newPassword`（6~32）
**SellerCreditVO**：`sellerId`、`nickname`、`avatar`、`avgScore`、`ratingCount`、`completedTrades`、`goodRate`

说明：登录失败对"用户不存在"与"密码错误"返回同一提示，避免账号枚举；昵称与头像为展示字段，账号与角色不可自行修改。

---

## 3. 商品 `/api/products`

| 方法 | 路径 | 权限 | 请求 | 响应 |
| --- | --- | --- | --- | --- |
| GET | `/api/products` | 游客 | `ProductQueryRequest` | `PageResult<ProductListVO>` |
| GET | `/api/products/mine` | 登录 | `ProductQueryRequest` | `PageResult<ProductListVO>` |
| GET | `/api/products/{id}` | 游客 | — | `ProductDetailVO` |
| POST | `/api/products` | 登录 | `ProductSaveRequest` | 新商品 ID |
| PUT | `/api/products/{id}` | 登录（仅本人） | `ProductSaveRequest` | `null` |
| PUT | `/api/products/{id}/off-shelf` | 登录（仅本人） | — | `null` |
| DELETE | `/api/products/{id}` | 登录（仅本人） | — | `null` |

**ProductQueryRequest**（查询参数）：`keyword`、`categoryId`、`minPrice`、`maxPrice`、`condition`、`status`、`sellerId`、`sortBy`（`created_at`/`price`/`view_count`，白名单，未知值回落最新优先）、`sortOrder`、`current`、`size`

**ProductSaveRequest**：

| 字段 | 约束 |
| --- | --- |
| `title` | 必填，≤100 |
| `categoryId` | 必填，且分类必须存在并处于启用状态 |
| `price` | 必填，0.01 ~ 99999.99 |
| `condition` | 必填，白名单：全新 / 99新 / 95新 / 9成新 / 8成新 / 7成新及以下 |
| `usageDuration` | ≤50 |
| `description` | ≤5000 |
| `defectDescription` | ≤5000 |
| `accessoryDescription` | ≤255 |
| `originalPackage` | 0 或 1 |
| `negotiable` | 0 或 1 |
| `campusId` | 可为空，指向校园交易点 |
| `locationText` | ≤100 |
| `imageUrls` | ≤5 张，且必须是本站 `/uploads/` 路径 |

说明：
- 公开列表**强制只返回在售商品**，调用方无法通过 `status` 参数查看他人待审核或已被拒绝的商品；
- 新建商品状态固定为 `PENDING`（待审核），审核通过后才进入公开列表；
- 编辑时"提交了什么就是什么"：清空的可选字段会真正写入 NULL；
- 被拒绝（`REJECTED`）的商品修改后自动回到 `PENDING` 并清空退回记录；
- `RESERVED`（已被预约）与 `SOLD`（已售出）的商品不可编辑；
- 已有交易记录的商品不允许删除（可改为下架）；
- 详情接口会自增浏览量，**卖家本人与管理员查看不计数**。

---

## 4. 分类与校园交易点 `/api/categories`、`/api/locations`

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/categories` | 游客 | 启用中的分类，按 `sort` 升序 |
| GET | `/api/locations` | 游客 | 启用中的校园交易点，可按 `campus`、`area` 过滤 |
| GET | `/api/locations/campuses` | 游客 | 去重后的校区列表，供级联选择使用 |

---

## 5. 收藏 `/api/favorites`

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/favorites` | 登录 | 我的收藏，分页 |
| POST | `/api/favorites/{productId}` | 登录 | 收藏；重复收藏由唯一约束兜底 |
| DELETE | `/api/favorites/{productId}` | 登录 | 取消收藏 |

---

## 6. 交易协商 `/api/trades`

| 方法 | 路径 | 权限 | 请求 | 说明 |
| --- | --- | --- | --- | --- |
| POST | `/api/trades` | 登录 | `TradeCreateRequest` | 发起交易并提交首个方案 |
| GET | `/api/trades` | 登录 | `role`、`status`、`current`、`size` | 我参与的交易，`role` 可取 `BUYER`/`SELLER` |
| GET | `/api/trades/{id}` | 交易双方 | — | 交易详情（方案、留言、预约、支付、退货协商） |
| POST | `/api/trades/{id}/proposals` | 交易双方 | `ProposalCreateRequest` | 提出新一轮方案，旧的 `PROPOSED` 转为 `SUPERSEDED` |
| POST | `/api/trades/{id}/proposals/{proposalId}/accept` | 对方 | — | 接受方案：生成预约、快照成交价、商品转 `RESERVED` |
| POST | `/api/trades/{id}/proposals/{proposalId}/reject` | 对方 | — | 拒绝方案；卖家拒绝首个意向会直接关闭交易 |
| POST | `/api/trades/{id}/messages` | 交易双方 | `TradeMessageRequest` | 发送留言（≤1000 字），不改变交易状态 |
| POST | `/api/trades/{id}/urgency` | 交易双方 | — | 加急提醒：短信（模拟）+ 站内通知，30 分钟冷却 |
| POST | `/api/trades/{id}/cancel` | 交易双方 | `TradeCancelRequest` | 取消交易，释放商品 |
| POST | `/api/trades/{id}/confirm/buyer` | 买家 | — | 确认收到；单方确认不会完成交易 |
| POST | `/api/trades/{id}/confirm/seller` | 卖家 | — | 确认交付 |

**TradeCreateRequest**：`productId`（必填，须为在售且非本人商品）、`proposal`（必填）

**ProposalCreateRequest**：

| 字段 | 约束 |
| --- | --- |
| `price` | 必填，> 0 |
| `campusLocationId` | 与 `locationText` 至少填一个；填了就必须是启用中的交易点 |
| `locationText` | ≤100 |
| `tradeDate` / `tradeTimeStart` | 必填；`tradeTimeEnd` 可空且不得早于开始时间 |
| `message` | ≤500 |
| `payChannel` | 可空，白名单：ALIPAY / WECHAT / BANK / OTHER（本项目不接受现金） |
| `payTiming` | 可空，白名单：PREPAY / ON_SITE / AFTER_INSPECT |
| `depositAmount` | 可空；填了必须 > 0 且小于成交价（留空表示全款） |

交易完成判定：**买卖双方都确认 + 已确认支付金额 ≥ 成交价**，三个条件同时满足才置为 `COMPLETED` 并把商品置为 `SOLD`。

---

## 7. 支付与担保 `/api/trades/{tradeId}/payments`

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/trades/{tradeId}/payments` | 买方（付款方） | 登记一笔支付 |
| POST | `/api/trades/{tradeId}/payments/{paymentId}/refund` | **买方（付款方）** | 发起退款申请 |
| POST | `/api/trades/{tradeId}/payments/{paymentId}/refund/confirm` | 卖方（收款方） | 同意退款 |
| POST | `/api/trades/{tradeId}/payments/{paymentId}/refund/reject` | 卖方（收款方） | 拒绝退款，支付回到原状态 |

**TradePaymentCreateRequest**：`payType`（EARNEST/ DEPOSIT/ BALANCE/ FULL/ OTHER）、`payChannel`、`amount`（> 0）、`thirdPartyNo`（≤64）、`voucherUrl`（≤255）、`remark`（≤255）

说明：登记即视为模拟支付网关确认，款项直接进入平台担保，因此**没有"卖家确认收款"这一步**；
本项目不接受现金交易，原先的现金渠道与免责提示确认参数已移除。

说明：退款申请**只能由付款方发起**——退款确认要求由收款方操作且不能是申请人，若允许收款方发起，这笔支付会永久卡在 `REFUND_REQUESTED` 并阻塞自动确认收货。

### 7.1 收款方式 `/api/me/payment-accounts`

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/me/payment-accounts` | 登录 | 我的收款方式（账号脱敏） |
| POST | `/api/me/payment-accounts` | 登录 | 新增；`PaymentAccountSaveRequest{channel, accountNo, accountName, isDefault}` |
| PUT | `/api/me/payment-accounts/{id}` | 登录（仅本人） | 修改 |
| POST | `/api/me/payment-accounts/{id}/default` | 登录（仅本人） | 设为默认 |
| DELETE | `/api/me/payment-accounts/{id}` | 登录（仅本人） | 删除 |

完整账号仅在交易内按需获取（`PaymentAccountRevealVO`），且每次查看都会写入 `payment_account_view_log` 留痕。

---

## 8. 退货退款 `/api/trades/{tradeId}/return`

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/trades/{tradeId}/return/proposals` | 交易双方 | 发起一轮退货方案（退款金额 + 当面退还时间地点） |
| POST | `/api/trades/{tradeId}/return/proposals/{proposalId}/accept` | 对方 | 接受方案 |
| POST | `/api/trades/{tradeId}/return/proposals/{proposalId}/reject` | 对方 | 拒绝方案 |
| POST | `/api/trades/{tradeId}/return/confirm/buyer` | 买家 | 确认已退还商品 |
| POST | `/api/trades/{tradeId}/return/confirm/seller` | 卖家 | 确认已收回商品 |

说明：退款只登记事实，实际退款由双方线下完成；约定时间超过宽限期仍未双确认会转「待管理员处理」。

---

## 9. 评价 `/api/trades/{tradeId}/rating`

| 方法 | 路径 | 权限 | 请求 | 说明 |
| --- | --- | --- | --- | --- |
| POST | `/api/trades/{tradeId}/rating` | 已完成交易的一方 | `RatingCreateRequest` | 互评，`UNIQUE(trade_id, rater_role)` 从数据库层防重复 |

**RatingCreateRequest**：`overallScore`（1~5，必填）、`descriptionScore`（1~5，卖家评买家时留空）、`communicationScore`（1~5）、`punctualityScore`（1~5）、`content`（≤500）

信用聚合口径：只统计 `status=1` 的评价（被管理员标记违规的不计入），好评定义为总体评分 ≥ 4 星。

---

## 9.1 当面交割验证 `/api/trades/{tradeId}/handover`（本次新增）

解决"声明无法验证"的问题：原本交易完成只看双方的确认声明，而卖家谎称已交付、
买家谎称未收到时陈述对称，管理员无从裁定。现在交割必须先由卖家出码、买家当面核销，
核销记录即"交割真的发生过"的客观凭据。

| 方法 | 路径 | 权限 | 请求 | 说明 |
| --- | --- | --- | --- | --- |
| POST | `/api/trades/{tradeId}/handover/code` | 卖家 | — | 生成/重新生成 6 位交割码；**明文只在响应里返回一次**，重新生成使旧码立即失效 |
| POST | `/api/trades/{tradeId}/handover/redeem` | 买家 | `HandoverRedeemRequest` | 当面核销交割码；核销成功即交割成立 |
| GET | `/api/trades/{tradeId}/handover` | 交易双方 | — | 查询交割状态（管理端走争议证据包） |

**HandoverRedeemRequest**：`code`（必填，6 位数字）、`latitude` / `longitude`（可选，浏览器定位授权后才有）、`photoUrls`（≤3 张，仅接受本站 `/uploads/` 路径）、`remark`（≤200）

**安全设计**：
- 交割码**只存 BCrypt 哈希**，平台不提供任何查询明文码的接口；
- `failed_attempts` 限制核销失败次数（5 次锁定），挡住对 6 位码空间的穷举；
- 交接照片 `resolve + normalize` 后必须仍在上传目录内（防路径穿越，同图片识别）。

**对交易完成的影响（重要）**：交易完成判定新增一道硬门槛——
必须存在 `status='REDEEMED'` 的交割记录。因此：
- 双方点"确认收货 / 确认交付"时若未核销，会被**直接拒绝**并提示先完成核销；
- **超时自动确认收货同样受此门槛约束**：没有核销记录时不再放款，而是按超时未完成
  释放商品，钱留在担保里等管理员裁定。这封住了"卖家假确认交付 + 买家沉默 → 自动放款"的漏洞。

---

## 10. 举报 `/api/reports`

| 方法 | 路径 | 权限 | 请求 | 说明 |
| --- | --- | --- | --- | --- |
| POST | `/api/reports` | 登录 | `ReportCreateRequest` | 提交举报；交易举报仅限交易参与方 |

**ReportCreateRequest**：`reportType`（PRODUCT / RATING / TRADE）、`productId` / `tradeId` / `ratingId`（与类型匹配，必填其一）、`reason`（必填，≤200）、`description`（≤2000）

---

## 11. 站内通知 `/api/notifications`

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/notifications` | 登录 | 我的通知，分页 |
| GET | `/api/notifications/unread-count` | 登录 | 未读数（顶栏铃铛） |
| POST | `/api/notifications/{id}/read` | 登录（仅本人） | 标记已读 |
| POST | `/api/notifications/read-all` | 登录 | 全部已读 |

---

## 12. 文件上传 `/api/files`

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/files/upload` | 登录 | `multipart/form-data`，字段名 `file`；返回 `/uploads/xxx` 路径 |

限制：仅 jpg/jpeg/png/webp、单文件 ≤ 5MB、服务端生成 UUID 文件名，返回路径必须是本站 `/uploads/` 前缀。

---

## 13. AI 辅助 `/api/ai`

全部接口需登录（管理端预审需管理员），只返回文本/结构化建议，**不修改任何业务数据**；
未配置 Key 或上游异常返回 503 友好提示，用户可手动完成操作。

| 方法 | 路径 | 权限 | 请求 | 响应 |
| --- | --- | --- | --- | --- |
| POST | `/api/ai/product-description` | 登录 | `AiDescriptionRequest` | 描述建议文本 |
| POST | `/api/ai/product-images` | 登录 | `AiImageRecognizeRequest` | `ProductDraftSuggestionVO` |
| POST | `/api/ai/price-reference` | 登录 | `PriceReferenceRequest` | `PriceReferenceVO` |
| POST | `/api/ai/trades/{tradeId}/summary` | 交易双方 | — | 协商摘要文本 |
| POST | `/api/ai/trades/{tradeId}/risk-tips` | 交易双方 | — | `TradeRiskTipsVO` |
| POST | `/api/ai/trades/{tradeId}/schedule-suggestions` | 交易双方 | `AiScheduleRequest` | `ScheduleSuggestionVO[]` |
| POST | `/api/ai/admin/product-review/{productId}` | 管理员 | — | `ProductReviewVO` |

**关键字段**

- `AiDescriptionRequest`：`title`（必填）、`categoryName`、`condition`、`usageDuration`、`description`、`defectDescription`、`accessoryDescription`
- `AiImageRecognizeRequest`：`imageUrls`（必填，≤5，仅本站上传路径）
- `AiScheduleRequest`：`availableTimes`（必填，≤200）、`preferredLocation`（≤100）
- `PriceReferenceRequest`：`productId`（详情页）或 `title` + `categoryId` + `condition`（发布/编辑页）
- `ProductDraftSuggestionVO`：`title`、`categoryId`、`categoryName`、`condition`、`usageDuration`、`description`、`defectDescription`、`accessoryDescription`、`uncertainFields`（照片里看不出来、不会自动填写的字段）
- `PriceReferenceVO`：`platformMin` / `platformMax` / `platformMedian`、`platformMatchedCount`（命中同类商品数）、`platformSampleSize`（剔除离群值后参与统计数）、`platformRemovedOutliers`、`platformConditionRelaxed`（是否因成色样本不足放宽到同类目）、`platformBasis`、`webItems`、`webSearchUsed`、`webSearchHint`、`summary`、`disclaimer`
- `TradeRiskTipsVO`：`aiUsed`（false 表示本次只有规则提示）、`tips[{level, title, detail, source}]`，`source` 区分 RULE / AI
- `ScheduleSuggestionVO`：`tradeDate`、`tradeTimeStart`、`locationId`（必须是启用中的校园交易点）、`locationName`、`reason`
- `ProductReviewVO`：`riskLevel`、`summary`、`points[{level, title, detail}]`（不含通过/退回结论）

**服务端硬校验**：时间地点推荐只接受命中平台交易点、日期晚于今天、时间格式合法的候选项；价格区间只使用平台统计与检索结果，模型不产出数字。

---

## 14. 管理端 `/api/admin`

所有接口均需 `ADMIN` 角色。

### 14.1 统计 `/api/admin/stats`

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/stats` | 计数卡片 + 图表数据（分类分布、近 14 天每日交易量 / 新增商品 / 新增用户） |

### 14.2 用户 `/api/admin/users`

| 方法 | 路径 | 请求 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/admin/users` | `keyword`、`role`、`status`、`current`、`size` | 用户列表 |
| POST | `/api/admin/users/{id}/status` | `StatusUpdateRequest{status}` | 启用/禁用（管理员账号不可被操作） |

### 14.3 商品审核 `/api/admin/products`

| 方法 | 路径 | 请求 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/admin/products` | `ProductQueryRequest` | 列表，`status=PENDING` 为待审核队列 |
| GET | `/api/admin/products/{id}` | — | 审核详情（商品全量属性、卖家账号与信用、分类/交易点状态、交易与举报记录），**不自增浏览量** |
| POST | `/api/admin/products/{id}/audit` | `ProductAuditRequest` | 通过 / 退回 |

**ProductAuditRequest**：`approved`（必填）；`approved=false` 时 `rejectReason`（≤255）与 `rejectAdvice`（≤500）**均必填**，两者都会展示给卖家。

### 14.4 评价管理 `/api/admin/ratings`

| 方法 | 路径 | 请求 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/admin/ratings` | `status`、`keyword`、`current`、`size` | 评价列表（含双方昵称与交易单号） |
| POST | `/api/admin/ratings/{id}/status` | `StatusUpdateRequest{status}` | `status=0` 标记违规、`status=1` 撤回标记 |

平台不删除评价；标记后该评价立即不再计入被评价人的信用聚合，撤回后重新计入。两个方向都是条件更新，并发下只有一方生效。

### 14.5 分类与交易点

| 方法 | 路径 | 请求 |
| --- | --- | --- |
| GET / POST | `/api/admin/categories` | `CategorySaveRequest{name, sort}` |
| PUT | `/api/admin/categories/{id}` | `CategorySaveRequest` |
| POST | `/api/admin/categories/{id}/status` | `StatusUpdateRequest` |
| DELETE | `/api/admin/categories/{id}` | 分类下有商品时只能停用 |
| GET / POST | `/api/admin/locations` | `LocationSaveRequest{campus, area, name, description, sort}` |
| PUT | `/api/admin/locations/{id}` | `LocationSaveRequest` |
| POST | `/api/admin/locations/{id}/status` | `StatusUpdateRequest` |
| DELETE | `/api/admin/locations/{id}` | 被商品或交易引用时只能停用 |

### 14.6 交易与争议

| 方法 | 路径 | 请求 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/admin/trades` | `status`、`refundStatus`、`keyword`、`current`、`size` | 交易列表，`refundStatus=NEEDS_MANUAL` 为待处理争议 |
| POST | `/api/admin/trades/{id}/cancel` | `TradeCancelRequest` | 强制关闭交易 |
| GET | `/api/admin/trades/{tradeId}/dispute` | — | 争议证据包（退货方案、支付记录、留言时间线、历史裁决，**以及交割验证记录与双方履约统计**） |
| POST | `/api/admin/trades/{tradeId}/dispute/refund-resolution` | `RefundResolutionRequest` | 裁决：`conclusion`（REFUND_APPROVED / REFUND_REJECTED / BACK_TO_NEGOTIATION）、`refundAmount`（可下调）、`reason`（≤500）、`extraAction`（NONE / DISABLE_BUYER / DISABLE_SELLER） |

**裁决结论会回写履约统计**（提交后不可撤销的累计计数）：

| 结论 | 计入 |
| --- | --- |
| `REFUND_APPROVED` | 双方 `dispute_total_count` +1，卖家 `dispute_lost_count` +1；若交割从未核销，卖家 `no_show_count` +1 |
| `REFUND_REJECTED` | 双方 `dispute_total_count` +1，买家 `dispute_lost_count` +1 |
| `BACK_TO_NEGOTIATION` | 双方 `dispute_total_count` +1（证据不足，不作不利认定） |

统计的目的：单笔争议往往证不出谁在撒谎，但"同一个人反复出现在同类争议里"是可用的模式证据。运维口径见 `user` 表的 `no_show_count` / `dispute_total_count` / `dispute_lost_count`。

### 14.7 举报处理 `/api/admin/reports`

| 方法 | 路径 | 请求 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/admin/reports` | `status`、`reportType`、`current`、`size` | 举报列表 |
| GET | `/api/admin/reports/{id}` | — | 举报详情（含被举报对象摘要） |
| POST | `/api/admin/reports/{id}/handle` | `ReportHandleRequest{upheld, action, handleResult}` | 处理举报 |

处置动作与举报类型绑定，不匹配会被拒绝：

| 动作 | 适用举报 | 效果 |
| --- | --- | --- |
| `OFF_SHELF_PRODUCT` | 商品 | 在售商品下架；待审核商品直接审核不通过；已预约商品需先关闭交易 |
| `MARK_RATING_VIOLATION` | 评价 | 评价标记违规，不再计入信用聚合 |
| `CANCEL_TRADE` | 交易 | 关闭交易，释放商品并作废预约与待决方案 |
| `DISABLE_USER` | 任意 | 禁用被举报人（管理员账号不可被禁用） |
| `NONE` | 任意 | 仅记录举报成立 |

### 14.8 服务费台账 `/api/admin/fees`

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/fees` | 服务费台账列表 |
| POST | `/api/admin/fees/{id}/settle` | 结算单笔服务费 |

---

## 15. 附录：枚举取值

| 枚举 | 取值 |
| --- | --- |
| 商品状态 | `DRAFT` / `PENDING` / `ON_SALE` / `RESERVED` / `SOLD` / `OFF_SHELF` / `REJECTED` |
| 交易状态 | `PENDING_CONFIRM` / `NEGOTIATING` / `RESERVED` / `MEETING` / `COMPLETED` / `CANCELLED` / `EXPIRED` / `REJECTED` |
| 方案状态 | `PROPOSED` / `ACCEPTED` / `REJECTED` / `SUPERSEDED` / `CANCELLED` |
| 预约状态 | `PENDING` / `CONFIRMED` / `CANCELLED` / `EXPIRED` / `COMPLETED` |
| 举报类型 / 状态 | 类型 `PRODUCT`/`RATING`/`TRADE`；状态 `PENDING`/`PROCESSING`/`RESOLVED`/`REJECTED` |
| 支付渠道 | `ALIPAY` / `WECHAT` / `BANK` / `OTHER`（不接受现金） |
| 支付类型 | `EARNEST`（定金）/ `DEPOSIT`（订金）/ `BALANCE`（尾款）/ `FULL`（全款）/ `OTHER` |
| 支付状态 | `DECLARED` / `ESCROWED` / `REFUND_REQUESTED` / `REFUNDED` / `RELEASED`（`DECLARED` 为瞬时中间态） |
| 退款状态 | `NEGOTIATING` / `AGREED` / `MEETING` / `COMPLETED` / `NEEDS_MANUAL` / `REJECTED` |
| 成色 | 全新 / 99新 / 95新 / 9成新 / 8成新 / 7成新及以下 |
| **交割验证状态** | `ISSUED`（卖家已出码待核销）/ `REDEEMED`（买家已当面核销，交易可完成的硬门槛）/ `CANCELLED` |
| 争议结论 | `REFUND_APPROVED` / `REFUND_REJECTED` / `BACK_TO_NEGOTIATION` |
| 通知类型 | `TRADE_URGENCY`（加急提醒）/ `TRADE_HANDOVER`（交割验证） |

---

## 16. 变更记录

| 日期 | 变更 |
| --- | --- |
| 本轮 | 新增**当面交割验证**（第 9.1 节，3 个接口）：交易完成判定增加"交割已核销"硬门槛，超时自动确认同样受约束；新增 `trade_handover` 表（库中表数 19 → **20**）、`user` 表履约统计三列；争议证据包增加交割记录与双方履约统计；裁决结论回写履约统计。交易接口数 11 → **14**，全库接口 72 → **75**。 |
