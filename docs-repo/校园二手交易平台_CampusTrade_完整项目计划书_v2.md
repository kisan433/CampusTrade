# CampusTrade 校园二手交易平台——完整项目计划书 v2.0

> **项目代号：CampusTrade**  
> **项目名称：校园二手交易平台**  
> **项目类型：大四实践课结课项目**  
> **推荐技术栈：Vue 3 + Spring Boot 3 + MySQL 8 + MyBatis-Plus + Spring Security + JWT + Element Plus + ECharts**  
> **核心定位：校园 + 二手 + 当面交易 + 多轮协商 + 卖家信用评价 + AI辅助**

---

## 一、项目定位

CampusTrade 不做成传统电商的“下单 → 在线支付 → 发货 → 物流 → 收货”模式，而是面向高校学生的**校园闲置物品撮合与线下交易管理平台**。

平台解决的问题：

- 校园闲置商品信息分散
- 买家难以判断卖家是否可靠
- 二手商品成色、瑕疵信息不透明
- 买卖双方需要多轮协商价格、时间和地点
- 传统聊天工具无法形成结构化交易记录
- 交易完成后缺少评价与卖家信用沉淀

因此平台围绕两个核心关键词设计：

### 1. 校园

- 同校 / 同校区交易
- 预设校园公共交易点
- 时间预约
- 校内当面验货
- 校园交易安全提示
- 可选校园路线 / 地点说明

### 2. 二手

- 商品成色
- 使用时长
- 瑕疵说明
- 配件情况
- 实物图片
- 是否议价
- 卖家信用与历史评价
- AI 商品描述优化和价格参考

---

# 二、项目目标

## 2.1 业务目标

构建一个完整的校园二手交易闭环：

```text
发布商品
   ↓
平台审核
   ↓
买家浏览
   ↓
查看商品与卖家信用
   ↓
发起交易
   ↓
买卖双方多轮协商
   ↓
AI辅助协商（可选）
   ↓
达成交易方案
   ↓
预约校园地点与时间
   ↓
线下当面验货
   ↓
双方确认交付
   ↓
交易完成
   ↓
买家评价卖家
   ↓
更新卖家信用
```

## 2.2 技术目标

完成一个具有以下能力的前后端分离项目：

- Vue 3 前端
- Spring Boot Java 后端
- MySQL 数据库
- RESTful API
- JWT 身份认证
- RBAC 权限控制
- 商品完整生命周期
- 搜索、筛选、分页
- 图片上传
- 多轮交易协商
- 校园交易点与预约
- 双方交易确认
- 卖家信用评价
- 举报与平台管理
- 管理员 Dashboard
- 基础安全防护
- AI 辅助功能

---

# 三、最终核心业务流程

## 3.1 买家完整路线

```text
首页
 ↓
搜索 / 分类浏览
 ↓
商品详情
 ↓
查看二手成色 / 瑕疵 / 图片
 ↓
查看卖家评分 / 历史评价 / 已完成交易数
 ↓
发起交易
 ↓
提出价格 + 时间 + 校园地点 + 留言
 ↓
进入交易协商会话
 ↓
买家 / 卖家多轮提出方案
 ↓
AI辅助推荐方案 / 总结协商记录（可选）
 ↓
双方确认最终方案
 ↓
预约成功
 ↓
到约定校园地点
 ↓
现场验货
 ↓
买家确认收到
 ↓
卖家确认交付
 ↓
交易完成
 ↓
买家评价卖家
```

## 3.2 卖家完整路线

```text
发布商品
 ↓
填写商品成色、瑕疵、使用时长、配件等信息
 ↓
上传实物图片
 ↓
选择校园交易区域 / 交易方式
 ↓
提交平台审核
 ↓
审核通过
 ↓
商品在售
 ↓
收到买家交易意向
 ↓
查看买家方案
 ↓
接受 / 拒绝 / 修改交易方案
 ↓
多轮协商
 ↓
双方确认最终方案
 ↓
预约交易
 ↓
到约定地点交付
 ↓
卖家确认交付
 ↓
交易完成
```

## 3.3 管理员路线

```text
管理员登录
 ↓
Dashboard
 ↓
审核待发布商品
 ↓
处理举报
 ↓
管理用户
 ↓
管理商品分类
 ↓
维护校园交易点
 ↓
查看交易统计
 ↓
查看异常交易 / 取消 / 过期记录
```

---

# 四、多轮交易协商——核心创新模块

## 4.1 为什么必须多轮协商

真实校园二手交易中，买卖双方经常需要协商：

- 最终价格
- 日期
- 具体时间
- 校园交易地点
- 是否愿意议价
- 交易备注

因此不能设计成“一次提交交易地点和时间就直接成功”。

## 4.2 推荐交易协商模型

系统核心实体不再只是传统 `Order`，建议采用：

```text
Trade
 ├── TradeProposal
 ├── TradeMessage
 ├── TradeAppointment
 ├── TradeConfirmation
 └── SellerRating
```

### Trade

代表一次买家与卖家之间的交易协商。

### TradeProposal

代表某一轮正式交易方案。

示例：

```text
第1轮
买家：120元 / 周三18:00 / 南门

第2轮
卖家：120元 / 周四18:00 / 图书馆一楼

第3轮
买家：110元 / 周四18:00 / 图书馆一楼

第4轮
卖家：115元 / 周四18:00 / 图书馆一楼

第5轮
买家：接受
```

系统最终显示当前有效方案：

```text
价格：115 元
日期：周四
时间：18:00
地点：图书馆一楼
状态：待双方确认
```

## 4.3 建议不要把协商单纯做成聊天

可以同时提供：

**聊天信息**：适合自然语言沟通。

**结构化交易方案**：适合真正改变交易状态。

例如：

```text
[普通消息]
“周四六点可以吗？”

[交易方案]
价格：115元
日期：周四
时间：18:00
地点：图书馆一楼
[接受方案] [修改方案] [拒绝方案]
```

这比单纯聊天更容易进行后端状态控制。

## 4.4 交易方案状态

```text
PROPOSED     已提出
ACCEPTED     已接受
REJECTED     已拒绝
SUPERSEDED   已被新方案替代
CANCELLED    已取消
```

只有双方确认的最终方案才能生成有效预约。

---

# 五、校园交易点与时间预约

## 5.1 校园交易点

建议系统预设公共交易地点，例如：

```text
第一食堂门口
图书馆入口
学校正门
体育馆入口
学生服务中心
```

数据库建立：

```text
campus_trade_location
```

字段建议：

```text
id
campus
name
area
description
status
created_at
updated_at
```

## 5.2 交易地点选择

优先使用平台预设地点：

```text
校区：[北校区 ▼]
区域：[生活区 ▼]
地点：[第一食堂门口 ▼]
```

必要时允许补充文字说明，但不建议把完全自由输入地址作为第一优先级。

## 5.3 时间预约

用户可以提出：

```text
日期：2026-09-20
时间：18:30
```

卖家可以修改：

```text
日期：2026-09-21
时间：19:00
```

最终生成：

```text
预约日期：2026-09-21
预约时间：19:00
交易点：图书馆入口
```

## 5.4 预约冲突校验

后端需要防止一个商品被多个买家同时锁定。

基本规则：

```text
商品必须 ON_SALE
 ↓
创建交易时进行数据库状态校验
 ↓
卖家接受方案时再次校验
 ↓
成功预约后商品进入 RESERVED / 交易中
```

如果项目允许同一个卖家管理多个商品，可以仅限制**同一商品同时存在一个有效预约交易**，避免复杂排程。

---

# 六、当面交易与确认机制

## 6.1 为什么采用当面交易

校园内通常具备距离短、见面方便等特点，因此平台重点支持：

> **校内公共区域当面验货 + 线下完成实际支付 + 平台记录交易状态**

## 6.2 平台不承担真实支付

第一版明确：

```text
平台负责：
商品展示
交易撮合
协商
预约
交易状态记录
评价
举报

平台不负责：
银行卡支付
微信 / 支付宝资金处理
资金托管
快递物流
```

交易金额仅用于平台记录与协商，不接入真实支付资金流。

## 6.3 双确认

到约定地点后：

```text
卖家：确认已交付
买家：确认已收到
```

双方都确认后：

```text
Trade → COMPLETED
Product → SOLD
```

单方不能直接把交易改成 `COMPLETED`。

---

# 七、卖家评分与信用体系

## 7.1 核心原则

只有**真实完成交易的买家**才能评价卖家。

流程：

```text
交易完成
 ↓
买家获得评价资格
 ↓
提交评分 + 评价
 ↓
公开展示
 ↓
更新卖家信用
```

## 7.2 商品详情页展示卖家信用

建议直接显示：

```text
卖家：张三

★★★★★ 4.8
综合信用评分

已完成交易：36
好评率：97%

[查看卖家评价]
```

买家正式发起交易前即可查看历史评价。

## 7.3 评价维度

建议采用：

```text
总体评分：1~5星
商品描述真实性：1~5
沟通态度：1~5
交易守时 / 履约：1~5
文字评价
```

这些维度比普通电商的物流评分更加符合校园二手交易。

## 7.4 防刷分规则

数据库设计建议：

```text
UNIQUE(trade_id, buyer_id)
```

保证一次实际交易最多产生一条买家评价。

同时：

- 只有 COMPLETED 交易可以评价
- 只能评价对应 seller_id
- 买家不能评价未完成交易
- 卖家不能评价自己
- 用户不能修改他人评价
- 违规评价通过举报由管理员处理

## 7.5 数据表

建议：

```text
seller_rating
```

字段：

```text
id
trade_id
seller_id
buyer_id
overall_score
description_score
communication_score
punctuality_score
content
status
created_at
updated_at
```

第一版不必单独维护统计表，平均分和好评率可以通过 SQL 聚合计算。

---

# 八、AI 辅助功能设计

> AI 是辅助层，不是交易决策者。任何 AI 建议都必须经过用户操作和后端业务规则校验后才能真正改变系统状态。

## 8.1 AI 功能优先级

| AI 功能 | 优先级 | 建议版本 |
|---|---:|---|
| AI 商品描述优化 | ★★★★★ | 第一版推荐 |
| AI 协商记录总结 | ★★★★★ | 第一版推荐 |
| AI 时间 / 地点方案推荐 | ★★★★★ | 第二优先 |
| AI 价格参考 | ★★★★☆ | 有余力再做 |
| AI 交易风险提示 | ★★★★☆ | 有余力再做 |
| AI 自由聊天机器人 | ★★☆☆☆ | 不建议作为核心 |
| AI 自动替双方确认交易 | ☆☆☆☆☆ | 禁止 |

## 8.2 AI 商品描述优化

用户输入：

```text
“苹果手机，很新，便宜卖。”
```

AI 提示补充：

- 使用时长
- 电池健康度
- 屏幕情况
- 是否维修
- 配件
- 原包装
- 瑕疵

然后生成更结构化的二手描述。

## 8.3 AI 协商摘要

当协商消息很多时，AI 提取：

```text
当前价格：115元
交易日期：周四
交易时间：18:30
交易地点：图书馆一楼
当前状态：等待双方确认
```

## 8.4 AI 时间 / 地点推荐

输入：

```text
买家可用时间
卖家可用时间
买家偏好地点
卖家偏好地点
```

AI 输出：

```text
推荐方案1
周四 18:00 / 图书馆一楼 / 匹配度92%

推荐方案2
周四 19:00 / 第一食堂门口 / 匹配度85%
```

AI 不能直接修改 `trade` 或 `appointment`。

正确流程：

```text
AI推荐
 ↓
用户点击“采用方案”
 ↓
正常业务接口
 ↓
后端重新校验
 ↓
更新交易方案
```

## 8.5 AI 价格参考

根据：

```text
商品名称
品牌 / 型号
成色
使用时间
原价
卖家描述
```

给出参考区间。

必须显示：

> AI 价格仅供参考，不代表真实市场价格或平台保证价格。

## 8.6 AI 风险提示

例如：

- 建议选择校园公开区域
- 对方频繁更改方案
- 对方要求转移到平台外付款
- 商品信息明显不足
- 商品描述存在风险表述

AI 只负责提示，不负责判断交易是否违法或绝对安全。

## 8.7 AI 数据安全

发送给外部 AI 服务的数据必须遵循最小化原则。

不要直接发送：

- 用户密码
- JWT
- 数据库连接信息
- API Key
- 无必要的用户隐私信息

优先只发送完成任务所需的商品描述、协商消息和非敏感交易参数。

---

# 九、用户与权限设计

## 9.1 USER

普通用户可以：

- 注册 / 登录 / 退出
- 浏览商品
- 搜索、筛选、分页
- 查看商品详情
- 查看卖家信用和评价
- 发布商品
- 修改 / 删除自己的商品
- 收藏商品
- 发起交易
- 多轮协商
- 预约校园地点与时间
- 查看交易
- 取消交易
- 完成交易确认
- 评价卖家
- 举报商品
- 修改个人资料

## 9.2 ADMIN

管理员可以：

- 用户管理
- 启用 / 禁用用户
- 商品审核
- 商品下架
- 分类管理
- 校园交易点管理
- 查看交易记录
- 举报处理
- 查看信用评价异常
- 查看 Dashboard

---

# 十、数据库最终建议

建议第一版控制在 10~12 张表。

```text
user
category
product
product_image
favorite
trade
trade_proposal
trade_message
campus_trade_location
trade_appointment
seller_rating
report
```

可选：

```text
operation_log
login_log
```

不建议为了显得复杂而增加无意义表。

## 10.1 user

```text
id
username
password
nickname
avatar
phone
role
status
created_at
updated_at
```

## 10.2 product

```text
id
user_id
category_id
title
description
price
condition
usage_duration
defect_description
accessory_description
original_package
negotiable
campus_id
location_text
status
view_count
created_at
updated_at
```

## 10.3 trade

```text
id
trade_no
product_id
buyer_id
seller_id
current_proposal_id
status
expire_at
created_at
updated_at
```

## 10.4 trade_proposal

```text
id
trade_id
proposer_id
price
campus_location_id
trade_date
trade_time_start
trade_time_end
message
status
version
created_at
```

`version` 可用于标识第几轮正式方案。

## 10.5 trade_message

```text
id
trade_id
sender_id
message_type
content
related_proposal_id
created_at
```

`message_type` 可以：

```text
TEXT
PROPOSAL
SYSTEM
AI_SUMMARY
```

## 10.6 trade_appointment

```text
id
trade_id
campus_location_id
trade_date
start_time
end_time
status
created_at
updated_at
```

## 10.7 seller_rating

如前文所述。

## 10.8 report

```text
id
reporter_id
product_id
trade_id
reason
description
status
created_at
updated_at
```

---

# 十一、状态机设计

## 11.1 商品状态

```text
PENDING      待审核
ON_SALE      在售
RESERVED     已被有效交易预约
SOLD         已售出
OFF_SHELF    已下架
REJECTED     审核拒绝
```

## 11.2 交易状态

```text
PENDING_CONFIRM  待卖家确认
NEGOTIATING      协商中
RESERVED         已预约
MEETING          交易中 / 待现场确认
COMPLETED        已完成
CANCELLED        已取消
EXPIRED          已过期
REJECTED         已拒绝
```

## 11.3 状态流转

```text
PENDING_CONFIRM
      ↓
NEGOTIATING
      ↓
RESERVED
      ↓
MEETING
      ↓
COMPLETED
```

异常：

```text
PENDING_CONFIRM → REJECTED
NEGOTIATING → CANCELLED
RESERVED → CANCELLED
RESERVED → EXPIRED
MEETING → CANCELLED（特殊情况）
```

状态只能由后端根据业务规则推进。

---

# 十二、技术架构

```text
Vue 3
 ├── Vue Router
 ├── Pinia
 ├── Axios
 ├── Element Plus
 └── ECharts
       │
       │ REST API / JSON
       ↓
Spring Boot
 ├── Controller
 ├── Service
 ├── Mapper
 ├── Security
 ├── DTO / VO
 ├── Exception
 ├── AI Service
 └── Common
       │
       ↓
MyBatis-Plus
       │
       ↓
MySQL 8
```

AI 独立为服务层：

```text
AI Controller / Service
        ↓
AI Provider Adapter
        ↓
外部模型 API
```

这样以后更换模型供应商时不需要大面积修改业务代码。

---

# 十三、后端项目结构

```text
backend/
src/main/java/com/example/campustrade/
├── controller/
├── service/
│   └── impl/
├── mapper/
├── entity/
├── dto/
├── vo/
├── security/
├── config/
├── exception/
├── ai/
├── common/
└── utils/
```

原则：

```text
Controller
    ↓
Service
    ↓
Mapper
    ↓
Database
```

不要把业务逻辑全部写在 Controller。

---

# 十四、前端项目结构

```text
frontend/
src/
├── api/
├── assets/
├── components/
├── layouts/
├── views/
│   ├── auth/
│   ├── product/
│   ├── trade/
│   ├── rating/
│   ├── user/
│   └── admin/
├── router/
├── store/
├── utils/
└── App.vue
```

建议组件化：

```text
ProductCard.vue
SellerRatingCard.vue
TradeProposalCard.vue
TradeTimeline.vue
TradeAppointmentCard.vue
AIAdviceCard.vue
```

---

# 十五、API 设计建议

## 15.1 认证

```http
POST /api/auth/register
POST /api/auth/login
POST /api/auth/logout
GET  /api/auth/me
```

## 15.2 商品

```http
GET    /api/products
GET    /api/products/{id}
POST   /api/products
PUT    /api/products/{id}
DELETE /api/products/{id}
POST   /api/products/{id}/view
```

## 15.3 收藏

```http
POST   /api/favorites/{productId}
DELETE /api/favorites/{productId}
GET    /api/favorites
```

## 15.4 交易

```http
POST /api/trades
GET  /api/trades
GET  /api/trades/{id}
POST /api/trades/{id}/proposals
POST /api/trades/{id}/proposals/{proposalId}/accept
POST /api/trades/{id}/proposals/{proposalId}/reject
POST /api/trades/{id}/cancel
POST /api/trades/{id}/confirm/buyer
POST /api/trades/{id}/confirm/seller
```

## 15.5 消息

```http
GET  /api/trades/{id}/messages
POST /api/trades/{id}/messages
```

第一版可以先采用普通 HTTP 轮询，不一定立即使用 WebSocket。

## 15.6 卖家评价

```http
GET  /api/sellers/{sellerId}/ratings
POST /api/trades/{tradeId}/rating
```

## 15.7 AI

```http
POST /api/ai/product-description
POST /api/ai/trade-summary
POST /api/ai/trade-recommendation
POST /api/ai/price-reference
POST /api/ai/risk-check
```

AI 接口必须经过正常登录和权限校验。

---

# 十六、统一返回结构

```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

失败：

```json
{
  "code": 400,
  "message": "商品不存在",
  "data": null
}
```

分页：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "records": [],
    "total": 100,
    "page": 1,
    "size": 10
  }
}
```

---

# 十七、安全设计

安全不是最后“补一个防 SQL 注入”的功能，而是贯穿所有模块。

## 17.1 SQL 注入

使用：

- MyBatis-Plus 参数化查询
- `#{}` 而不是危险的 `${}` 用户输入拼接
- 动态排序字段使用白名单
- 输入参数校验

不要通过关键词黑名单解决 SQL 注入。

## 17.2 密码

使用：

```text
BCryptPasswordEncoder
```

密码数据库中只能保存哈希后的结果，绝对不能明文保存。

## 17.3 JWT

JWT 用于身份认证，但不等于权限授权。

需要结合：

```text
Authentication
+
Authorization
```

## 17.4 越权

所有修改、删除、评价、确认等重要接口必须由后端检查当前用户身份。

例如：

```text
用户A修改商品B
 ↓
后端查询商品B.owner_id
 ↓
与当前JWT用户ID比较
 ↓
不一致 → 403
```

前端隐藏按钮不能代替后端授权。

## 17.5 XSS

- 用户文本默认按纯文本处理
- 不随意使用 `v-html`
- 对必须展示 HTML 的场景进行严格清洗

## 17.6 文件上传

商品图片：

```text
jpg
jpeg
png
webp
```

建议：

```text
单文件 ≤ 5MB
单商品 ≤ 5张
```

文件名由后端使用 UUID 生成，不直接信任用户文件名。

## 17.7 登录防爆破

建议：

```text
短时间连续失败
→ 临时限制登录
```

## 17.8 接口限流

高风险接口重点限制：

```text
登录
举报
发布商品
创建交易
AI调用
```

AI 接口尤其需要限流，防止被恶意大量调用产生费用。

## 17.9 CORS / CSRF

CORS 只允许实际前端来源。

如果认证采用 Authorization Header 的 JWT 方案，仍需正确配置跨域策略，并明确 Cookie / Token 的安全模型。

## 17.10 异常信息

对客户端：

```text
服务器内部错误
```

详细异常写入服务端日志，不把 Java 堆栈、SQL、数据库地址返回给用户。

## 17.11 敏感配置

不要把以下内容上传 Git：

```text
数据库密码
JWT Secret
AI API Key
第三方密钥
```

建议使用：

```text
环境变量
.env
application-local.yml
```

## 17.12 最小数据库权限

生产 / 演示环境尽量不要让应用直接使用 MySQL root。

## 17.13 AI 安全

AI 请求禁止包含：

```text
密码
JWT
API Key
数据库连接信息
```

同时必须防止 AI 输出直接绕过业务接口写入数据库。

---

# 十八、分阶段开发计划

> **强烈建议严格按照阶段顺序开发。完成一阶段并通过验收后再进入下一阶段。**

---

## 阶段 0：需求冻结与项目范围确认

### 目标

把最终需求固定下来，避免开发中频繁推翻架构。

### 任务

- 确定项目名称 CampusTrade
- 确定角色 USER / ADMIN
- 确定核心交易流程
- 确定多轮协商机制
- 确定校园交易点机制
- 确定卖家评价机制
- 确定 AI 第一版范围
- 明确不做真实支付和物流

### 交付物

```text
需求说明
功能清单
业务流程图
状态机草图
数据库初稿
```

### 验收

任何核心功能不再出现“今天加、明天删”的情况。

---

## 阶段 1：开发环境与项目骨架

### 任务

前端：

- Vue 3
- Vite
- Router
- Pinia
- Axios
- Element Plus
- ECharts

后端：

- Spring Boot
- Maven
- MyBatis-Plus
- Spring Security
- JWT

### 验收

```text
Vue 能启动
Spring Boot 能启动
MySQL 能连接
Git 仓库能正常提交
```

---

## 阶段 2：数据库正式设计

### 任务

完成：

```text
user
category
product
product_image
favorite
trade
trade_proposal
trade_message
campus_trade_location
trade_appointment
seller_rating
report
```

### 交付物

```text
database/campustrade.sql
ER 图
字段说明
状态说明
```

### 验收

```text
删除并重建数据库
SQL可以一次性执行成功
```

---

## 阶段 3：用户注册、登录与权限

### 任务

- 注册
- BCrypt
- 登录
- JWT
- 获取当前用户
- 退出
- USER / ADMIN
- 路由守卫
- 接口权限

### 验收

- 错误密码不能登录
- 普通用户不能访问管理员 API
- 被禁用用户不能继续正常操作

---

## 阶段 4：商品模块

### 任务

- 首页
- 商品列表
- 分类
- 搜索
- 排序
- 分页
- 商品详情
- 发布商品
- 编辑商品
- 删除商品
- 图片上传
- 审核
- 上下架
- 二手属性

### 重点

商品必须突出：

```text
成色
瑕疵
使用时长
配件
实物图片
议价
```

### 验收

完整跑通：

```text
发布 → 审核 → 上架 → 查看 → 下架 / 删除
```

---

## 阶段 5：校园交易点模块

### 任务

- 校区
- 交易区域
- 交易点
- 地点说明
- 管理员维护

### 验收

买家 / 卖家只能选择有效交易点。

---

## 阶段 6：收藏模块

### 任务

- 收藏
- 取消收藏
- 我的收藏

### 验收

不能重复收藏同一商品。

---

## 阶段 7：交易模块——基础交易意向

### 任务

- 发起交易
- 买家留言
- 初始价格
- 初始时间
- 初始地点
- 基础状态

### 后端检查

```text
商品存在
商品在售
买家不是卖家
不存在冲突有效交易
地点有效
时间合法
```

---

## 阶段 8：多轮协商模块 ⭐核心阶段

### 任务

- Trade
- TradeProposal
- TradeMessage
- 多轮方案
- 接受 / 拒绝 / 修改
- 历史方案
- 当前有效方案
- 协商状态机

### 必须实现

```text
方案1
 ↓
方案2
 ↓
方案3
 ↓
方案4
```

历史方案不能被覆盖，必须保留。

### 验收

双方可以完成至少 3 轮协商，并且最终只能有一个有效交易方案。

---

## 阶段 9：交易预约与当面确认 ⭐核心阶段

### 任务

- 生成预约
- 商品进入 RESERVED
- 到场状态 MEETING
- 买家确认
- 卖家确认
- 交易完成
- 商品 SOLD
- 取消
- 过期

### 验收

```text
协商 → 预约 → 到场 → 双确认 → 完成
```

完整闭环。

---

## 阶段 10：卖家信用评价 ⭐核心阶段

### 任务

- 评分
- 多维评价
- 历史评论
- 平均分
- 好评率
- 完成交易数
- 商品详情页展示
- 举报评价

### 验收

只有完成交易的买家才能评价，而且一次交易只能评价一次。

---

## 阶段 11：举报与管理员后台

### 任务

- 商品举报
- 交易举报
- 用户管理
- 商品审核
- 交易管理
- 分类管理
- 校园交易点管理
- 举报处理

### 验收

管理员可以完成一条从发现违规到处理完成的完整闭环。

---

## 阶段 12：Dashboard 数据统计

### 任务

ECharts 展示：

```text
用户数
商品数
在售商品
完成交易
交易成功率
商品分类占比
每日交易量
```

### 验收

图表数据来自数据库，而不是写死。

---

## 阶段 13：AI 功能

> 推荐在核心交易流程稳定以后再加入 AI。

### 第一优先级

- AI 商品描述优化
- AI 协商摘要

### 第二优先级

- AI 时间 / 地点方案推荐

### 第三优先级

- AI 价格参考
- AI 风险提示

### 验收

AI 出错或不可用时，正常交易功能不能崩溃。

必须支持：

```text
AI失败
 ↓
返回友好提示
 ↓
用户仍可手动完成交易
```

---

## 阶段 14：UI 与交互优化

### 任务

- 统一颜色
- 统一间距
- 统一按钮
- 商品卡片
- 协商时间线
- 交易状态标签
- 卖家信用卡片
- AI 推荐卡片
- 空状态
- Loading
- 错误提示
- 响应式

### 验收

保证主要页面视觉统一，不出现默认组件堆叠感。

---

## 阶段 15：安全加固

### 检查

```text
SQL注入
越权
JWT
密码
XSS
文件上传
CORS
异常泄露
限流
登录爆破
敏感配置
AI Key保护
```

### 验收

至少完成：

```text
普通用户无法删除别人商品
普通用户无法访问管理员 API
不能重复评价
不能购买自己的商品
不能对已售商品重复发起有效交易
不能上传非允许文件
AI接口不能匿名无限调用
```

---

## 阶段 16：完整测试与 Bug 修复

### 功能测试

```text
注册
登录
搜索
发布
审核
收藏
交易
协商
预约
确认
评价
举报
后台
AI
```

### 异常测试

```text
错误密码
重复用户名
空标题
负价格
不存在商品
不存在用户
重复收藏
重复交易
时间冲突
恶意参数
越权请求
```

---

## 阶段 17：项目整理与最终提交

### 项目目录

```text
CampusTrade/
├── frontend/
├── backend/
├── database/
├── docs/
├── README.md
└── .gitignore
```

### 必须准备

```text
README.md
campustrade.sql
项目源码
接口文档
数据库设计
测试报告
部署说明
```

---

# 十九、编码注意事项

## 19.1 不要一次性让 AI 生成完整项目

错误：

```text
“请直接生成完整校园二手交易平台。”
```

正确：

```text
请只实现当前阶段的商品模块。
不要修改用户认证模块。
先列出需要新增和修改的文件。
完成后给出测试方法。
```

## 19.2 数据库先于业务代码

推荐顺序：

```text
需求
 ↓
ER / 表结构
 ↓
状态机
 ↓
API
 ↓
Service业务
 ↓
Vue页面
```

## 19.3 Controller 不写复杂业务

保持：

```text
Controller → Service → Mapper
```

## 19.4 金额使用 BigDecimal

Java：

```java
BigDecimal price;
```

MySQL：

```sql
DECIMAL(10,2)
```

## 19.5 数据库与 Java 命名

数据库：

```text
user_id
created_at
trade_id
```

Java：

```text
userId
createdAt
tradeId
```

## 19.6 DTO / VO

不要直接把 Entity 全量返回前端。

## 19.7 后端始终重新验证

任何重要业务都不能相信前端：

```text
价格
用户ID
商品状态
交易状态
权限
评价资格
```

都必须后端校验。

## 19.8 Git

推荐提交信息：

```text
feat: 完成用户登录
feat: 完成二手商品发布
feat: 完成多轮交易协商
feat: 完成卖家评价
feat: 增加AI商品描述优化
fix: 修复交易状态越权问题
```

---

# 二十、AI 编程工具使用规范

## 推荐开发节奏

```text
阅读项目文档
 ↓
理解当前阶段
 ↓
列出修改文件
 ↓
实现最小功能
 ↓
启动项目
 ↓
运行测试
 ↓
修复问题
 ↓
提交 Git
 ↓
进入下一阶段
```

## 每次让 AI 编码时要求

```text
1. 不修改无关模块
2. 遵循当前项目目录
3. 遵循已有命名规范
4. 不擅自增加依赖
5. 不修改数据库结构，除非任务明确要求
6. 不绕过权限验证
7. 给出修改文件清单
8. 给出测试步骤
9. 说明潜在风险
```

## AI 生成代码后人工检查

重点检查：

```text
SQL是否安全
权限是否正确
异常是否处理
边界情况
并发状态
输入校验
接口返回结构
是否破坏已有功能
```

---

# 二十一、测试重点

## 21.1 交易状态测试

例如：

```text
A商品在售
 ↓
买家1发起交易
 ↓
买家2不能获得同一个有效预约
 ↓
卖家接受
 ↓
生成预约
 ↓
买家确认 + 卖家确认
 ↓
商品 SOLD
```

## 21.2 多轮协商测试

```text
方案1
 ↓
方案2
 ↓
方案3
 ↓
接受方案3
```

检查方案1、2仍然保留历史记录，而只有方案3为最终有效方案。

## 21.3 信用评价测试

```text
未完成交易 → 不能评价
完成交易 → 可以评价
同一交易再次评价 → 拒绝
评价非本卖家 → 拒绝
```

## 21.4 AI 故障测试

AI API 超时 / 返回错误时：

```text
不能导致整个交易失败
不能修改交易状态
不能泄露 API Key
```

---

# 二十二、答辩重点

不要只展示 CRUD。

推荐演示以下完整故事：

```text
学生登录
 ↓
搜索二手机械键盘
 ↓
打开商品详情
 ↓
查看成色、瑕疵、图片
 ↓
查看卖家 4.8 分和历史评价
 ↓
发起交易
 ↓
买家提出“120元 / 周四18:00 / 图书馆”
 ↓
卖家修改为“115元 / 周四18:30 / 图书馆一楼”
 ↓
AI总结双方已经达成的内容
 ↓
双方确认
 ↓
预约交易
 ↓
现场验货
 ↓
双方确认完成
 ↓
买家评价卖家
 ↓
后台 Dashboard 显示交易数据变化
```

这个演示路线能够一次展示：

- Vue 页面
- Java 后端
- MySQL 数据
- JWT
- 权限
- 状态机
- 多轮协商
- 校园交易点
- 二手属性
- 信用评价
- AI
- 管理后台

---

# 二十三、最终提交成果

```text
CampusTrade/
│
├── frontend/
├── backend/
├── database/
│   └── campustrade.sql
├── docs/
│   ├── 需求分析.md
│   ├── 系统设计.md
│   ├── 数据库设计.md
│   ├── API接口文档.md
│   ├── 测试报告.md
│   └── 部署说明.md
├── README.md
└── .gitignore
```

学校若要求论文 / 课程设计报告，可采用：

```text
摘要
第一章 绪论
第二章 相关技术
第三章 需求分析
第四章 系统设计
第五章 系统实现
第六章 系统测试
第七章 总结与展望
参考文献
```

---

# 二十四、最终版本功能优先级

## P0：必须完成

```text
用户注册登录
JWT
权限
商品发布 / 审核 / 浏览
搜索 / 分类 / 分页
图片上传
校园交易点
交易意向
多轮协商
预约
双确认
交易完成
卖家评分
管理员后台
安全基础防护
```

## P1：强烈推荐

```text
AI商品描述优化
AI协商摘要
AI时间地点推荐
举报
Dashboard
商品浏览量
```

## P2：有时间再做

```text
AI价格参考
AI风险提示
评价回复
聊天实时推送
校园路线展示
```

## 不建议第一版

```text
真实在线支付
复杂物流
WebSocket实时聊天（不是必要条件）
微服务
复杂推荐算法
实时GPS
大规模分布式部署
```

---

# 二十五、最终项目验收清单

## 功能

- [ ] 用户可以注册登录
- [ ] USER / ADMIN 权限正常
- [ ] 用户可以发布二手商品
- [ ] 商品必须经过审核
- [ ] 商品支持二手成色、瑕疵、图片
- [ ] 支持搜索 / 分类 / 分页
- [ ] 支持收藏
- [ ] 支持校园交易地点
- [ ] 支持多轮交易协商
- [ ] 支持交易预约
- [ ] 支持双方确认
- [ ] 支持交易完成
- [ ] 完成交易后商品变 SOLD
- [ ] 只有完成交易才能评价卖家
- [ ] 商品详情可以查看卖家评分和历史评价
- [ ] 支持举报
- [ ] 管理员支持商品 / 用户 / 交易 / 举报管理
- [ ] Dashboard 数据来自数据库
- [ ] 至少完成 2 个 AI 功能

## 安全

- [ ] SQL 注入基础防护
- [ ] BCrypt 密码
- [ ] JWT 认证
- [ ] RBAC
- [ ] 越权防护
- [ ] XSS 基础防护
- [ ] 文件上传限制
- [ ] 异常信息不泄露
- [ ] CORS 正确配置
- [ ] 登录防爆破 / 基础限流
- [ ] AI API Key 不进入前端和 Git
- [ ] 敏感配置未提交 Git

## 工程

- [ ] README 可指导启动
- [ ] SQL 可以重新初始化
- [ ] 前后端独立启动正常
- [ ] Git 提交记录清晰
- [ ] 依赖版本固定合理
- [ ] 没有 node_modules / target 等垃圾文件
- [ ] 最终演示流程完整

---

# 二十六、推荐的最终开发原则

```text
先需求，再设计

先数据库，再接口

先后端核心业务，再前端联调

先完成真实交易闭环，再增加 AI

先保证安全，再做炫技功能

一次只开发一个阶段

每完成一个阶段就测试

每完成一个阶段就 Git commit

任何重要业务规则都由后端最终决定

AI 只能辅助，不能绕过正常业务流程
```

---

# 二十七、项目一句话介绍

答辩时可以这样介绍：

> **CampusTrade 是一个面向高校学生的校园二手交易平台，围绕校园内闲置商品交易场景，提供商品发布、审核、搜索、卖家信用评价、多轮交易协商、校园交易点预约、当面验货与双方确认等功能，并通过 AI 提供商品描述优化、协商总结和交易方案推荐等辅助能力。**

---

# 二十八、最终项目定位总结

CampusTrade 的核心不是“做一个缩小版淘宝”，而是：

```text
             CampusTrade
                  │
       ┌──────────┼──────────┐
       ↓          ↓          ↓
     校园        二手       信用
       │          │          │
   校园交易点   成色/瑕疵    卖家评分
   时间预约     实物图片     历史评价
   当面验货     可议价       交易记录
       │          │          │
       └──────────┼──────────┘
                  ↓
             多轮交易协商
                  ↓
              AI辅助决策
                  ↓
             线下交易完成
```

只要围绕这几个核心点展开，项目就能同时满足：

- 大四课程设计的开发规模
- Vue + Java 的技术要求
- 前后端分离要求
- 数据库设计要求
- 安全设计要求
- 实际校园交易场景
- AI 功能展示
- 最终答辩展示效果

> **推荐开发策略：先完成 P0，再完成 P1，最后视剩余时间增加 P2。不要为了功能数量牺牲稳定性。**


## 附：支付与担保的最终口径（本次修订）

平台采用**闲鱼式模拟担保**，资金路径为「买家 → 平台担保（模拟）→ 卖家」：

- 卖家在个人中心登记支付宝/微信/银行卡账号，作为**平台放款目标**，不展示给买家；
- 买家按方案约定的渠道付款，登记即视为支付网关确认，款项进入担保（**本项目不接受现金交易**，所有付款都走线上渠道登记）；
- 交易完成标准＝双方确认交付与收货 + 已到位款项不少于成交价；付款可能是最后一步，读详情时会再判一次；
- **超时自动确认**：预约时间过后 3 天（可配置）双方未确认、款项已到位且无待处理退款时，系统自动确认收货并放款；
- **退货退款**：本版本只做「买家发起 → 卖家同意/拒绝」两步，待处理退款会暂停自动确认；寄回与签收留待后续；
- **平台服务费**：成交价 1%（最低 0.5 元、最高 20 元），每笔成交统一计费，在放款时生成台账；平台不接触真实资金，无钱包与余额，退款只登记事实；
- 注意：原 6.2 节「平台不负责资金处理」的表述已被本节取代，担保与自动确认均为**模拟实现**，不接真实支付通道与短信网关。


### 补充：退货协商（校内面交，不走物流）

校内当面交易的退货不适用"寄回 + 签收"，改为与购买流程同构的协商：

- 交易完成后任一方可发起退货协商，复用 trade_proposal（phase=RETURN）承载多轮方案，历史完整保留；
- 每轮方案包含：退款金额（**允许小于成交价，即部分退款**）、当面退还日期时间、校园交易点与说明；
- 对方可接受或提出新方案；达成一致后状态转 AGREED，到点转 MEETING；
- 当面退还后双方双确认（买家确认已退还 / 卖家确认已收回）→ 退款登记生效，支付记录转 REFUNDED；
- 约定时间超过 3 天未双确认 → NEEDS_MANUAL **转管理员处理，平台不自动退款、不自动放款**；
- 平台只登记退款结果，实际退款由双方当面结清。


### 补充：管理端如何处理超时争议

退货协商超时（约定时间 + 3 天未双确认）置为 NEEDS_MANUAL 并进入管理端队列，规则是**既不自动退款也不自动放款**：

- 队列入口：管理端「交易管理」按退货协商状态筛选，仪表盘提供「待处理争议」计数；
- 处理依据是证据包：退货方案多轮历史、支付记录与凭证、协商与系统留言时间线、当面确认状态、历史裁决；
- 三种裁决：**退款成立**（可下调金额、支持部分退款，支付转 REFUNDED）、**退款不成立**（担保款放行给卖家）、**退回继续协商**（双方可再提方案）；
- 每次裁决写入 trade_dispute_resolution 留痕（处理人、结论、裁定金额、理由、状态前后），同一争议可多次处理保留历史；
- 可附加处置：禁用买卖双方账号（处置失败不影响裁决本身）。
