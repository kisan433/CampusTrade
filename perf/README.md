# 性能与并发测试

对应计划书「阶段 16 完整测试」中的性能与并发部分。两个工具都针对**运行中的后端**，
不依赖 Spring 测试容器。

---

## 1. 接口性能测试（JMeter）

### 1.1 计划说明

`campus-trade.jmx`：

- **setUp 线程组**：登录一次拿到 token，并用 JSR223 提升为全局属性
  （提取结果是线程局部变量，跨线程组读不到，必须转成属性才能被主线程组使用）
- **主线程组**：50 线程、10 秒爬坡、循环 10 次 = 2000 次请求，混合压四个读接口
  - `GET /api/products`（公开列表）
  - `GET /api/products/{id}`（商品详情）
  - `GET /api/categories`
  - `GET /api/admin/stats`（管理端仪表盘聚合）
- **刻意不压登录接口**：登录有防爆破（5 次失败锁定）与限流（10 次/分钟），
  压它测出来的只会是限流器，不是服务能力；因此登录只在 setUp 里调用一次

### 1.2 运行

```powershell
# 1) 起后端（需先在 application-local.yml 配好 DB 密码与 JWT 密钥）
java -jar backend/build/libs/campus-second-hand-1.0.0.jar

# 2) 跑压测，并生成 HTML 报告
jmeter -n -t perf\campus-trade.jmx `
    -l perf\result\results.jtl -e -o perf\result\html
```

线程数与循环次数可通过用户定义变量 `THREADS`、`LOOPS` 调整。

### 1.3 实测结果（50 线程 × 10 循环，2001 个样本，0 错误）

| 接口 | 样本 | 平均 | P95 | 最大 |
| --- | ---: | ---: | ---: | ---: |
| `GET /api/admin/stats` | 500 | 14.3ms | 28ms | 76ms |
| `GET /api/products/{id}` | 500 | 10.8ms | 18ms | 37ms |
| `GET /api/products` | 500 | 8.4ms | 16ms | 127ms |
| `GET /api/categories` | 500 | 3.4ms | 7ms | 11ms |
| 合计 | 2001 | 9ms | — | 1338ms（含冷启动的那次登录） |

吞吐 **165.9 请求/秒**，错误率 0%。

单用户串行基线（便于对照）：`stats` 32ms、商品详情 17ms、商品列表 17ms、分类 7ms。

### 1.4 压测发现的性能问题（已修）

首次压测吞吐只有 **75/s、平均 414ms**。逐接口排查后发现瓶颈不在 SQL 本身，
而在 `mybatis-plus.configuration.log-impl` 配的 **StdOutImpl**：
每条 SQL 都同步写标准输出，50 并发下成为串行点。

关闭 SQL 日志后（`application.yml` 已改为默认 `NoLoggingImpl`，可用
`MYBATIS_LOG_IMPL` 临时打开）：

| 指标 | 修复前 | 修复后 |
| --- | ---: | ---: |
| 吞吐 | 75/s | **165.9/s** |
| 平均延迟 | 414ms | **9ms** |
| 仪表盘聚合平均 | 887ms | **14.3ms** |

---

## 2. 并发一致性测试

### 2.1 覆盖场景

`ConcurrencyCheck.java` 用 20 个线程同时发同一个请求，验证"只有一个能成功"：

| 场景 | 依赖的保障机制 |
| --- | --- |
| 多个管理员同时审核同一件待审核商品 | `UPDATE ... WHERE status = 'PENDING'` 条件更新 |
| 同一用户并发重复收藏同一商品 | `UNIQUE(user_id, product_id)` 唯一约束 |
| 交易双方同时接受同一份方案 | 方案与商品状态的条件更新 |
| 同一买家并发重复对同一商品发起交易 | `uk_active_trade`（进行中交易唯一）唯一约束 |

### 2.2 运行

需要 JDK 17 + Jackson + MySQL 驱动。最简单的做法是用工程已有的依赖（Gradle 缓存）：

```powershell
$jar = (Get-ChildItem "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1\com.mysql" -Recurse -Filter "mysql-connector-j-*.jar").FullName
$jackson = (Get-ChildItem "<gradle 缓存>\com.fasterxml.jackson.core" -Recurse -Filter "*.jar" |
            Where-Object { $_.Name -notmatch "sources|javadoc" }).FullName
java --class-path (($jackson + $jar) -join ';') perf\ConcurrencyCheck.java <数据库密码>
```

### 2.3 实测结果

```
[通过] 并发审核同一商品         -> 商品 49 20 并发审核 -> 成功 1 次，失败 19 次，已还原为待审核
[通过] 同一用户并发重复收藏     -> 商品 43 20 并发收藏 -> 成功 1 次，其余被唯一约束拦下，已清理
[通过] 并发接受同一方案         -> 交易 37 同一方案 20 并发接受 -> 成功 1 次，其余被状态机拦下，交易已取消
[通过] 同一买家并发重复发起交易 -> 商品 43 20 并发发起交易 -> 成功 1 次，库中仅 1 条进行中交易，已取消清理
```

> 注意 `POST /api/trades` 有 30 次/分钟的限流，短时间内反复重跑本脚本可能触发 429，
> 建议间隔一分钟以上再跑。

### 2.4 并发测试发现的问题（已修）

该脚本第一次运行时，**并发审核同一商品有 10 个请求同时返回成功**：
`ProductServiceImpl.audit` 原来是"先查状态、再无条件 `updateById`"，
并发下同一次审核被重复执行。已改为条件更新（`WHERE status = 'PENDING'`），
修复后同样场景只有 1 次成功。

顺带把 `offShelf` 也改成条件更新：它与"接受方案把商品预约掉"并发时，
原本可能出现"交易以为商品已预约、商品却已下架"的错位。

测试脚本执行完会自行还原数据（把商品改回待审核、取消收藏与测试交易），可直接重复运行。

### 2.5 并发发起交易的缺口（已修）

`createTrade` 里的 `requireTradable` 与 `requireNoOngoingTrade` 都是"先查后写"，
两步之间没有互斥，数据库当时也只有 `uk_trade_no` 与普通索引 `idx_product_status`，
没有能兜住"进行中交易唯一"的约束。**临时去掉约束复现时，20 并发有 8 次成功**，
库里会留下 8 条重复的进行中交易（各带一条方案与协商留言）。

修复方式是在 `trade` 表上加了生成列 + 唯一索引：

```sql
`active_key` VARCHAR(64) GENERATED ALWAYS AS (
    CASE WHEN `status` IN ('COMPLETED','CANCELLED','EXPIRED','REJECTED')
         THEN NULL
         ELSE CONCAT(`product_id`, '-', `buyer_id`) END) STORED,
UNIQUE KEY `uk_active_trade` (`active_key`)
```

终态取 NULL，而 MySQL 唯一索引不约束 NULL，于是只对"进行中"的交易生效：
同一个买家对同一个商品最多一条进行中交易，交易结束后可以再次发起。
`TradeServiceImpl.createTrade` 捕获 `uk_active_trade` 冲突并翻译成
与 `requireNoOngoingTrade` 一致的提示（"您已对该商品发起过交易，请勿重复发起"），
所以正常路径的友好提示没有变化，只是并发路径从"插入两条"变成"第二条被拦"。

需要说明的是，这一处缺口**不会造成超卖**：商品占用只发生在接受方案那一步，
那里本来就有条件更新挡着；重复交易的影响是脏数据与重复的协商消息。
