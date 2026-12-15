# CampusTrade 校园二手交易平台 — 部署说明 v1.0

对应计划书「阶段 17 交付物 · 部署说明」。适用于课程演示环境与单机部署。

---

## 1. 环境要求

| 组件 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 17 | 后端编译与运行 |
| MySQL | 8.x | 字符集 utf8mb4 |
| Node.js | 20+ | 前端构建（仅开发/打包需要） |
| Gradle | 8.x | 仓库自带 `backend/gradlew`，无需另装 |
| Nginx | 任意稳定版 | 生产部署时托管前端静态文件并反向代理接口（可选） |

---

## 2. 数据库准备

1. 建库并导入结构与演示数据：

   ```bash
   mysql -u root -p -e "CREATE DATABASE campus_second_hand DEFAULT CHARACTER SET utf8mb4;"
   mysql -u root -p campus_second_hand < backend/database/campus.sql
   ```

   `campus.sql` 会建 20 张表，并写入 7 个分类、校园交易点与 3 个演示账号（admin / studentA / studentB，密码均为 `admin123`）。

2. **已有旧库升级**：如果数据库是用早期版本的 `campus.sql` 建的，需要补加审核退回意见列：

   ```sql
   ALTER TABLE product ADD COLUMN reject_advice VARCHAR(500) DEFAULT NULL AFTER reject_reason;
   ```

   （新的 `campus.sql` 已包含该列，重新建库则不需要。）

3. **生产/演示环境建议不要用 root**：为应用单独建账号并只授予本库权限（SRS 17.12 最小权限原则）：

   ```sql
   CREATE USER 'campus_app'@'localhost' IDENTIFIED BY '<强密码>';
   GRANT SELECT, INSERT, UPDATE, DELETE ON campus_second_hand.* TO 'campus_app'@'localhost';
   ```

---

## 3. 配置项

### 3.1 敏感配置放哪里

**仓库里不含任何明文凭据**：`application.yml` 中数据库密码与 JWT 密钥只有 `${ENV_VAR}` 占位、没有默认值。
因此启动前必须通过下面任一方式提供，否则会直接报
`Could not resolve placeholder 'DB_PASSWORD' / 'JWT_SECRET'` 而失败（这是有意的，避免默认凭据随仓库外流）。

- 方式一（推荐本地开发）：写入 `backend/src/main/resources/application-local.yml`，该文件已被 `.gitignore` 忽略；
  默认 profile 为 `local`，启动时会自动加载。

  ```yaml
  spring:
    datasource:
      password: <数据库密码>
  jwt:
    secret: <至少 32 字节的随机串>
  platform:
    ai:
      api-key: <DeepSeek API Key>
  ```

- 方式二（推荐容器/服务器）：用环境变量注入，见下表。

### 3.2 环境变量清单

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | `localhost` / `3306` / `campus_second_hand` | 数据库连接 |
| `DB_USERNAME` | `root` | 数据库账号（建议改为专用账号） |
| `DB_PASSWORD` | 无（必填） | 数据库密码 |
| `JWT_SECRET` | 无（必填） | JWT 签名密钥，至少 32 字节；更换后所有已登录会话失效 |
| `JWT_EXPIRATION` | `86400000` | token 有效期（毫秒），默认 24 小时 |
| `SPRING_PROFILES_ACTIVE` | `local` | 默认激活 local profile 以加载本地覆盖配置 |
| `UPLOAD_PATH` | `uploads/` | 图片保存目录（生产建议用绝对路径） |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | 允许的前端来源，多个用逗号分隔 |
| `AI_ENABLED` | `true` | 置 `false` 可整体关闭 AI 辅助 |
| `DEEPSEEK_API_KEY` | 空 | 留空则 AI 接口统一返回 503 友好提示，业务不受影响 |
| `AI_MODEL` / `AI_VISION_MODEL` | `deepseek-chat` / `deepseek-flash` | 文本模型 / 多模态模型 |
| `AI_MAX_TOKENS` / `AI_VISION_MAX_TOKENS` | `800` / `1500` | 回复长度上限 |
| `AI_TIMEOUT_SECONDS` | `20` | AI 调用超时，超时按"AI 不可用"降级 |
| `AI_PRICE_SEARCH_API_KEY` | 空 | 价格参考的多平台检索；留空则只用平台统计口径 |
| `AI_PRICE_SEARCH_BASE_URL` | `https://api.tavily.com` | 检索服务地址（默认按 Tavily 接口形状实现） |
| `LOGIN_MAX_FAILURES` / `LOGIN_FAILURE_WINDOW_MINUTES` / `LOGIN_LOCK_MINUTES` | `5` / `15` / `10` | 登录防爆破阈值 |
| `RETURN_GRACE_DAYS` / `REFUND_REVIEW_GRACE_DAYS` | `3` / `3` | 退货与退款超时转人工的宽限期（天） |

---

## 4. 后端部署

### 4.1 打包与启动

```bash
cd backend
./gradlew bootJar                 # Windows: gradlew.bat bootJar
java -jar build/libs/campus-second-hand-1.0.0.jar
```

- 默认端口 8080，可用 `--server.port=xxxx` 覆盖
- 上传目录默认是相对路径 `uploads/`，解析为**启动时的工作目录**，建议显式指定：

  ```bash
  java -jar build/libs/campus-second-hand-1.0.0.jar --upload.path=/var/lib/campus/uploads/
  ```

### 4.2 后台运行与日志

```bash
nohup java -jar build/libs/campus-second-hand-1.0.0.jar > logs/app.log 2>&1 &
```

启动成功的标志：日志出现 `Started CampusApplication in ... seconds` 且端口处于监听状态。
注意：`java -jar` 运行中的进程会锁定 jar 文件，`gradlew clean` 会失败；重新部署时先停服务再覆盖 jar。

---

## 5. 前端构建与部署

### 5.1 构建

```bash
cd frontend
npm install
npm run build        # 类型检查 + 构建，产物在 dist/
```

开发调试用 `npm run dev`（默认 5173，Vite 已把 `/api` 与 `/uploads` 代理到 8080）。

### 5.2 Nginx 反向代理示例

```nginx
server {
    listen 80;
    server_name campus.example.com;

    # 前端静态文件（Vue Router history 模式需要回退到 index.html）
    root /var/www/campus/dist;
    index index.html;
    location / {
        try_files $uri $uri/ /index.html;
    }

    # 后端接口
    location /api/ {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    }

    # 商品图片
    location /uploads/ {
        proxy_pass http://127.0.0.1:8080;
    }

    client_max_body_size 25m;   # 与后端 max-request-size 保持一致
}
```

部署时同步调整 `CORS_ALLOWED_ORIGINS` 为实际的前端地址；若前端与后端同域（如上例），浏览器请求不带跨域，CORS 配置不影响。

---

## 6. 上线前检查清单

- [ ] `DB_PASSWORD`、`JWT_SECRET`、`DEEPSEEK_API_KEY` 通过环境变量或 `application-local.yml` 提供，**未写入任何提交物**
- [ ] `JWT_SECRET` 使用全新随机值（更换后所有历史 token 失效）
- [ ] 数据库使用专用低权限账号，而非 root
- [ ] `UPLOAD_PATH` 指向独立可写目录，并确认磁盘余量（单文件 ≤ 5MB，单商品 ≤ 5 张）
- [ ] `CORS_ALLOWED_ORIGINS` 只包含实际前端来源
- [ ] 反向代理开启 HTTPS；JWT 通过 `Authorization` 头传递，注意不要在前端日志里打印 token
- [ ] 数据库定期备份（`mysqldump campus_second_hand`）
- [ ] `AI_ENABLED` 与 `AI_PRICE_SEARCH_*` 按是否提供 Key 明确配置，避免上线后接口报错

---

## 7. 常见问题

| 现象 | 原因与处理 |
| --- | --- |
| 启动即失败，提示 `Could not resolve placeholder 'DB_PASSWORD' / 'JWT_SECRET'` | 未提供凭据。按第 3.1 节写入本地配置或用环境变量注入 |
| 启动失败，`Access denied for user` | 数据库账号/密码不正确，或未给该库授权 |
| `gradlew clean` 报文件被占用 | 后端进程正在运行并锁定 jar；先停服务 |
| 接口返回 401 | 未登录或 token 过期/密钥已更换；重新登录 |
| 接口返回 429 | 触发限流或登录失败次数过多；等待窗口过去（60 秒）或锁定期（10 分钟） |
| AI 接口返回 503 | 未配置 `DEEPSEEK_API_KEY` 或上游异常；不影响发布、协商等正常业务 |
| 图片上传成功但打不开 | `UPLOAD_PATH` 与 Nginx 的 `/uploads/` 代理指向不一致 |
| 列表数据为空 | 新库只带演示账号，商品需要先发布并通过审核 |
