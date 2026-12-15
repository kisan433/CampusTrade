-- ============================================================
-- CampusTrade 校园二手交易平台 数据库脚本
-- 对齐《软件需求规格说明书 SRS v1.0》与《完整项目计划书 v2.0》
--
-- 共 19 张表：
--   1  user                    用户
--   2  category                 商品分类
--   3  product                  商品（含二手属性）
--   4  product_image            商品图片
--   5  favorite                 收藏
--   6  campus_trade_location    校园公共交易点
--   7  trade                    交易（一次买卖协商）
--   8  trade_proposal           交易方案（每一轮协商）
--   9  trade_message            交易消息（沟通 + 系统事件）
--  10  trade_appointment        交易预约
--  11  seller_rating            卖家评价
--  12  report                   举报
--  13  trade_urgency            交易加急提醒（短信为模拟下发）
--  14  notification             站内通知（顶栏未读提示）
--  15  user_payment_account     卖家收款方式（支付宝/微信/银行卡）
--  16  trade_payment            交易支付记录（定金/订金/尾款/全款，含担保态）
--  17  trade_fee                平台服务费台账（按成交额计费）
--  18  payment_account_view_log 收款账号查看留痕
--  19  trade_dispute_resolution 管理员争议裁决留痕
--
-- 本脚本可重复执行：每张表先 DROP 再 CREATE，执行后得到干净的初始状态。
-- 验收标准（计划书阶段2）：SQL 可一次性执行成功。
-- ============================================================

CREATE DATABASE IF NOT EXISTS campus_second_hand
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE campus_second_hand;

SET NAMES utf8mb4;

-- 旧版一次性下单表已被 trade 系列 4 张表取代，显式清理避免重建后残留
DROP TABLE IF EXISTS `orders`;

-- ============================================================
-- 1. 用户表
-- ============================================================
DROP TABLE IF EXISTS `user`;
CREATE TABLE `user` (
    `id`         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `username`   VARCHAR(50)  NOT NULL COMMENT '登录账号',
    `password`   VARCHAR(255) NOT NULL COMMENT 'BCrypt密文，禁止明文存储',
    `nickname`   VARCHAR(50)  NOT NULL COMMENT '昵称',
    `avatar`     VARCHAR(255) DEFAULT NULL COMMENT '头像URL',
    `phone`      VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
    `role`       VARCHAR(20)  NOT NULL DEFAULT 'USER' COMMENT '角色: USER/ADMIN',
    `status`     TINYINT      NOT NULL DEFAULT 1 COMMENT '状态: 1=启用, 0=禁用',
    -- 令牌版本：改密码或退出登录时自增，JWT 里带上该值，校验时与库中比对，
    -- 从而让"凭据变更"后此前签发的 token 立即失效（JWT 无状态，服务端不维护会话）。
    `token_version` INT       NOT NULL DEFAULT 0 COMMENT '令牌版本：改密码/退出登录时自增，使旧 token 失效',
    -- 履约与争议统计：单笔争议往往证不出谁在撒谎，
    -- 但"同一个人反复出现在同类争议里"是可用的模式证据，争议证据包会一并返回。
    `no_show_count`       INT NOT NULL DEFAULT 0 COMMENT '被裁定未履约的累计次数',
    `dispute_total_count` INT NOT NULL DEFAULT 0 COMMENT '累计参与争议次数',
    `dispute_lost_count`  INT NOT NULL DEFAULT 0 COMMENT '累计争议败诉次数',
    `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`),
    KEY `idx_role` (`role`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- ============================================================
-- 2. 商品分类表
-- ============================================================
DROP TABLE IF EXISTS `category`;
CREATE TABLE `category` (
    `id`         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name`       VARCHAR(50) NOT NULL COMMENT '分类名称',
    `sort`       INT         NOT NULL DEFAULT 0 COMMENT '排序序号，越小越靠前',
    `status`     TINYINT     NOT NULL DEFAULT 1 COMMENT '状态: 1=启用, 0=禁用（SRS 26 分类管理）',
    `created_at` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_name` (`name`),
    KEY `idx_status_sort` (`status`, `sort`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品分类表';

-- ============================================================
-- 3. 商品表
--    注意：`condition` 是 MySQL 8 保留字。实体类必须使用
--    @TableField("`condition`") 强制反引号，否则 MyBatis-Plus
--    生成的查询会语法报错。
-- ============================================================
DROP TABLE IF EXISTS `product`;
CREATE TABLE `product` (
    `id`                    BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`               BIGINT        NOT NULL COMMENT '卖家ID',
    `category_id`           BIGINT        NOT NULL COMMENT '分类ID',
    `title`                 VARCHAR(100)  NOT NULL COMMENT '商品名称',
    `description`           TEXT          DEFAULT NULL COMMENT '商品描述',
    `price`                 DECIMAL(10,2) NOT NULL COMMENT '商品标价',
    `condition`             VARCHAR(20)   NOT NULL COMMENT '成色: 全新/99新/95新/9成新/8成新/7成新及以下',
    `usage_duration`        VARCHAR(50)   DEFAULT NULL COMMENT '使用时长',
    `defect_description`    TEXT          DEFAULT NULL COMMENT '瑕疵说明',
    `accessory_description` VARCHAR(255)  DEFAULT NULL COMMENT '配件情况',
    `original_package`      TINYINT       NOT NULL DEFAULT 0 COMMENT '原包装: 1=有, 0=无',
    `negotiable`            TINYINT       NOT NULL DEFAULT 1 COMMENT '是否议价: 1=可议价, 0=不议价',
    `campus_id`             BIGINT        DEFAULT NULL COMMENT '校区/交易区域ID',
    `location_text`         VARCHAR(100)  DEFAULT NULL COMMENT '交易地点说明',
    `status`                VARCHAR(20)   NOT NULL DEFAULT 'PENDING' COMMENT '状态: DRAFT/PENDING/ON_SALE/RESERVED/SOLD/OFF_SHELF/REJECTED',
    `reject_reason`         VARCHAR(255)  DEFAULT NULL COMMENT '审核拒绝原因（SRS 24）',
    `reject_advice`         VARCHAR(500)  DEFAULT NULL COMMENT '审核退回时的修改意见（SRS 24）',
    `view_count`            INT           NOT NULL DEFAULT 0 COMMENT '浏览次数',
    `created_at`            DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`            DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_category_id` (`category_id`),
    KEY `idx_status_created` (`status`, `created_at`),
    KEY `idx_title` (`title`),
    KEY `idx_price` (`price`),
    -- 关键词检索：标题 + 描述，用 ngram 分词器以支持中文。
    -- ngram_token_size 默认为 2，单字关键词命中不了，服务层会退回 LIKE。
    FULLTEXT KEY `ft_product_search` (`title`, `description`) WITH PARSER ngram
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品表';

-- ============================================================
-- 4. 商品图片表
-- ============================================================
DROP TABLE IF EXISTS `product_image`;
CREATE TABLE `product_image` (
    `id`         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `product_id` BIGINT       NOT NULL COMMENT '商品ID',
    `image_url`  VARCHAR(255) NOT NULL COMMENT '图片访问路径',
    `sort`       INT          NOT NULL DEFAULT 0 COMMENT '排序序号，0为封面',
    `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_product_sort` (`product_id`, `sort`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品图片表';

-- ============================================================
-- 5. 收藏表
--    UNIQUE(user_id, product_id) 从数据库层保证不能重复收藏（SRS 19）
-- ============================================================
DROP TABLE IF EXISTS `favorite`;
CREATE TABLE `favorite` (
    `id`         BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`    BIGINT   NOT NULL COMMENT '用户ID',
    `product_id` BIGINT   NOT NULL COMMENT '商品ID',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_product` (`user_id`, `product_id`),
    KEY `idx_product_id` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收藏表';

-- ============================================================
-- 6. 校园公共交易点表（计划书 5.1）
-- ============================================================
DROP TABLE IF EXISTS `campus_trade_location`;
CREATE TABLE `campus_trade_location` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `campus`      VARCHAR(50)  NOT NULL COMMENT '校区',
    `area`        VARCHAR(50)  DEFAULT NULL COMMENT '区域，如生活区/教学区',
    `name`        VARCHAR(100) NOT NULL COMMENT '交易点名称',
    `description` VARCHAR(255) DEFAULT NULL COMMENT '地点说明',
    `sort`        INT          NOT NULL DEFAULT 0 COMMENT '排序序号',
    `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态: 1=启用, 0=停用',
    `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_campus_status` (`campus`, `status`),
    KEY `idx_area` (`area`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='校园公共交易点表';

-- ============================================================
-- 7. 交易表（取代旧版 orders，承载多轮协商）
--
--    双确认字段内联于此，不单独建 trade_confirmation 表：
--    计划书 10 要求第一版控制在 10~12 张表，且确认动作仅
--    2 个布尔位 + 2 个时间戳，独立成表属过度设计。
--
--    状态机（计划书 11.2 / 11.3）：
--      正常 PENDING_CONFIRM → NEGOTIATING → RESERVED → MEETING → COMPLETED
--      异常 PENDING_CONFIRM→REJECTED / NEGOTIATING→CANCELLED
--           RESERVED→CANCELLED / RESERVED→EXPIRED / MEETING→CANCELLED
--    状态只能由后端根据业务规则推进。
-- ============================================================
DROP TABLE IF EXISTS `trade`;
CREATE TABLE `trade` (
    `id`                  BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    `trade_no`            VARCHAR(32)   NOT NULL COMMENT '交易编号，T+时间戳+随机数',
    `product_id`          BIGINT        NOT NULL COMMENT '商品ID',
    `buyer_id`            BIGINT        NOT NULL COMMENT '买家ID',
    `seller_id`           BIGINT        NOT NULL COMMENT '卖家ID',
    `current_proposal_id` BIGINT        DEFAULT NULL COMMENT '当前有效方案ID，接受方案时回填',
    `final_price`         DECIMAL(10,2) DEFAULT NULL COMMENT '成交价快照，不随商品标价变动（SRS 18）',
    `status`              VARCHAR(20)   NOT NULL DEFAULT 'PENDING_CONFIRM' COMMENT '状态: PENDING_CONFIRM/NEGOTIATING/RESERVED/MEETING/COMPLETED/CANCELLED/EXPIRED/REJECTED',
    `expire_at`           DATETIME      DEFAULT NULL COMMENT '过期时间，RESERVED 后超期则推进为 EXPIRED',
    `buyer_confirmed`     TINYINT       NOT NULL DEFAULT 0 COMMENT '买家确认收到: 1=已确认',
    `buyer_confirmed_at`  DATETIME      DEFAULT NULL COMMENT '买家确认时间',
    `seller_confirmed`    TINYINT       NOT NULL DEFAULT 0 COMMENT '卖家确认交付: 1=已确认',
    `seller_confirmed_at` DATETIME      DEFAULT NULL COMMENT '卖家确认时间',
    `refund_status`       VARCHAR(20)   DEFAULT NULL COMMENT '退货协商状态: NEGOTIATING/AGREED/MEETING/COMPLETED/NEEDS_MANUAL',
    `refund_amount`       DECIMAL(10,2) DEFAULT NULL COMMENT '协商一致的退款金额，可小于成交价（部分退款）',
    `refund_buyer_confirmed`  TINYINT   NOT NULL DEFAULT 0 COMMENT '买家确认已退还: 1=是',
    `refund_seller_confirmed` TINYINT   NOT NULL DEFAULT 0 COMMENT '卖家确认已收回: 1=是',
    `created_at`          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    -- 进行中交易的唯一键：终态取 NULL（MySQL 唯一索引不约束 NULL，因此历史终态交易可以有多条），
    -- 非终态取「商品-买家」。这样即使并发重复发起，数据库层也只允许落一条。
    `active_key`          VARCHAR(64)   GENERATED ALWAYS AS (
        CASE WHEN `status` IN ('COMPLETED','CANCELLED','EXPIRED','REJECTED')
             THEN NULL
             ELSE CONCAT(`product_id`, '-', `buyer_id`)
        END) STORED COMMENT '进行中交易的唯一键，终态为 NULL',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_trade_no` (`trade_no`),
    UNIQUE KEY `uk_active_trade` (`active_key`),
    KEY `idx_product_status` (`product_id`, `status`),
    KEY `idx_buyer_id` (`buyer_id`),
    KEY `idx_seller_id` (`seller_id`),
    KEY `idx_status` (`status`),
    KEY `idx_expire_at` (`expire_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='交易表';

-- ============================================================
-- 8. 交易方案表（每一轮正式方案，历史必须完整保留）
--    UNIQUE(trade_id, version) 保证一轮一条、历史不被覆盖（SRS 12）
-- ============================================================
DROP TABLE IF EXISTS `trade_proposal`;
CREATE TABLE `trade_proposal` (
    `id`                 BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    `trade_id`           BIGINT        NOT NULL COMMENT '交易ID',
    `proposer_id`        BIGINT        NOT NULL COMMENT '提议者ID',
    `price`              DECIMAL(10,2) NOT NULL COMMENT '本轮提议价格',
    `campus_location_id` BIGINT        DEFAULT NULL COMMENT '预设校园交易点ID',
    `location_text`      VARCHAR(100)  DEFAULT NULL COMMENT '自定义地点说明（SRS 15 允许自定义）',
    `trade_date`         DATE          NOT NULL COMMENT '交易日期',
    `trade_time_start`   TIME          NOT NULL COMMENT '开始时间',
    `trade_time_end`     TIME          DEFAULT NULL COMMENT '结束时间',
    `message`            VARCHAR(500)  DEFAULT NULL COMMENT '留言',
    `pay_channel`        VARCHAR(20)   DEFAULT NULL COMMENT '约定的支付渠道: ALIPAY/WECHAT/BANK/OTHER（本项目不接受现金）',
    `pay_timing`         VARCHAR(20)   DEFAULT NULL COMMENT '约定的付款时机: PREPAY=先付/ON_SITE=当面付/AFTER_INSPECT=验货后付',
    `deposit_amount`     DECIMAL(10,2) DEFAULT NULL COMMENT '约定的定金或订金金额，为空表示全款',
    `phase`              VARCHAR(10)   NOT NULL DEFAULT 'TRADE' COMMENT '协商阶段: TRADE=购买协商/RETURN=退货协商',
    `status`             VARCHAR(20)   NOT NULL DEFAULT 'PROPOSED' COMMENT '状态: PROPOSED/ACCEPTED/REJECTED/SUPERSEDED/CANCELLED',
    `version`            INT           NOT NULL DEFAULT 1 COMMENT '第几轮方案，从1递增',
    `created_at`         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_trade_phase_version` (`trade_id`, `phase`, `version`),
    KEY `idx_trade_status` (`trade_id`, `status`),
    KEY `idx_proposer_id` (`proposer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='交易方案表';

-- ============================================================
-- 9. 交易消息表（自然语言沟通 + 系统事件）
-- ============================================================
DROP TABLE IF EXISTS `trade_message`;
CREATE TABLE `trade_message` (
    `id`                  BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    `trade_id`            BIGINT      NOT NULL COMMENT '交易ID',
    `sender_id`           BIGINT      DEFAULT NULL COMMENT '发送者ID，系统消息为NULL',
    `message_type`        VARCHAR(20) NOT NULL DEFAULT 'TEXT' COMMENT '类型: TEXT/PROPOSAL/SYSTEM（AI_SUMMARY 预留至阶段13）',
    `content`             TEXT        DEFAULT NULL COMMENT '消息内容',
    `related_proposal_id` BIGINT      DEFAULT NULL COMMENT '关联的方案ID',
    `created_at`          DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_trade_created` (`trade_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='交易消息表';

-- ============================================================
-- 10. 交易预约表
--     UNIQUE(trade_id) 是并发的第二道防线：即使商品状态位被绕过，
--     同一交易也插不进第二个预约。
-- ============================================================
DROP TABLE IF EXISTS `trade_appointment`;
CREATE TABLE `trade_appointment` (
    `id`                 BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `trade_id`           BIGINT       NOT NULL COMMENT '交易ID',
    `campus_location_id` BIGINT       DEFAULT NULL COMMENT '预设校园交易点ID',
    `location_text`      VARCHAR(100) DEFAULT NULL COMMENT '地点说明',
    `trade_date`         DATE         NOT NULL COMMENT '预约日期',
    `start_time`         TIME         NOT NULL COMMENT '开始时间',
    `end_time`           TIME         DEFAULT NULL COMMENT '结束时间',
    `status`             VARCHAR(20)  NOT NULL DEFAULT 'CONFIRMED' COMMENT '状态: PENDING/CONFIRMED/CANCELLED/EXPIRED/COMPLETED',
    `phase`              VARCHAR(10)  NOT NULL DEFAULT 'TRADE' COMMENT '预约阶段: TRADE=交易预约/RETURN=退货约定',
    `created_at`         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_trade_phase` (`trade_id`, `phase`),
    KEY `idx_trade_date` (`trade_date`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='交易预约表';

-- ============================================================
-- 11. 卖家评价表
--     UNIQUE(trade_id, buyer_id) 防刷分（计划书 7.4）：
--     一次真实交易最多产生一条买家评价。
--     平均分/好评率/完成交易数不建统计表，由 SQL 聚合实时计算。
-- ============================================================
DROP TABLE IF EXISTS `seller_rating`;
CREATE TABLE `seller_rating` (
    `id`                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `trade_id`            BIGINT       NOT NULL COMMENT '交易ID',
    `seller_id`           BIGINT       NOT NULL COMMENT '卖家ID',
    `buyer_id`            BIGINT       NOT NULL COMMENT '买家ID',
    `rater_role`          VARCHAR(8)   NOT NULL DEFAULT 'BUYER' COMMENT '评价人角色: BUYER=买家评卖家, SELLER=卖家评买家',
    `overall_score`       TINYINT      NOT NULL COMMENT '总体评分 1~5',
    `description_score`   TINYINT      DEFAULT NULL COMMENT '商品描述真实性 1~5（卖家评买家时不填）',
    `communication_score` TINYINT      NOT NULL COMMENT '沟通态度 1~5',
    `punctuality_score`   TINYINT      NOT NULL COMMENT '守时履约 1~5',
    `content`             VARCHAR(500) DEFAULT NULL COMMENT '文字评价',
    `status`              TINYINT      NOT NULL DEFAULT 1 COMMENT '状态: 1=正常, 0=管理员判定违规（不计入评分）',
    `created_at`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_trade_rater` (`trade_id`, `rater_role`),
    KEY `idx_seller_status` (`seller_id`, `status`),
    KEY `idx_buyer_status` (`buyer_id`, `status`),
    KEY `idx_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='交易互评表（买家评卖家 / 卖家评买家，由 rater_role 区分）';

-- ============================================================
-- 12. 举报表
--     用户提交 + 管理员处理（见 AdminReportController）。
-- ============================================================
DROP TABLE IF EXISTS `report`;
CREATE TABLE `report` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `reporter_id`   BIGINT       NOT NULL COMMENT '举报人ID',
    `report_type`   VARCHAR(20)  NOT NULL DEFAULT 'PRODUCT' COMMENT '类型: PRODUCT/RATING/TRADE',
    `product_id`    BIGINT       DEFAULT NULL COMMENT '被举报商品ID',
    `trade_id`      BIGINT       DEFAULT NULL COMMENT '被举报交易ID',
    `rating_id`     BIGINT       DEFAULT NULL COMMENT '被举报评价ID',
    `reason`        VARCHAR(200) NOT NULL COMMENT '举报原因',
    `description`   TEXT         DEFAULT NULL COMMENT '详细描述',
    `handle_result` VARCHAR(255) DEFAULT NULL COMMENT '管理员处理结果',
    `handler_id`    BIGINT       DEFAULT NULL COMMENT '处理人ID',
    `handled_at`    DATETIME     DEFAULT NULL COMMENT '处理时间',
    `status`        VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT '状态: PENDING/PROCESSING/REJECTED/RESOLVED',
    `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_reporter_id` (`reporter_id`),
    KEY `idx_type_status` (`report_type`, `status`),
    KEY `idx_product_id` (`product_id`),
    KEY `idx_trade_id` (`trade_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='举报表';

-- ============================================================
-- 13. 交易加急提醒表
--     平台用短轮询而非 WebSocket，等待对方响应的一方可以点「加急」，
--     平台按其手机号发送短信提醒。本项目不接真实短信网关，
--     channel=SMS 时仅模拟下发（status 记 SENT），对方未绑定手机号则降级为站内提醒。
--     单独建表而不是只写一条留言：冷却判断与加急次数统计都需要按人按时间查询。
-- ============================================================
DROP TABLE IF EXISTS `trade_urgency`;
CREATE TABLE `trade_urgency` (
    `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `trade_id`       BIGINT       NOT NULL COMMENT '交易ID',
    `user_id`        BIGINT       NOT NULL COMMENT '发起加急的用户ID',
    `user_role`      VARCHAR(8)   NOT NULL COMMENT '发起人角色: BUYER/SELLER',
    `target_user_id` BIGINT       NOT NULL COMMENT '被提醒的对方用户ID',
    `sms_sent`       TINYINT      NOT NULL DEFAULT 0 COMMENT '是否发送短信（模拟）: 1=是, 0=对方未绑定手机号',
    `in_app_sent`    TINYINT      NOT NULL DEFAULT 1 COMMENT '是否写入站内通知: 恒为 1，站内通知不依赖手机号',
    `content`        VARCHAR(255) DEFAULT NULL COMMENT '提醒内容',
    `status`         VARCHAR(16)  NOT NULL DEFAULT 'SENT' COMMENT '下发状态: SENT/FAILED',
    `created_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '加急时间',
    PRIMARY KEY (`id`),
    KEY `idx_trade_user_time` (`trade_id`, `user_id`, `created_at`),
    KEY `idx_target_user` (`target_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='交易加急提醒表';

-- ============================================================
-- 14. 站内通知表
--     平台没有 WebSocket，用户也不一定立刻回到具体页面，
--     因此每条主动提醒都要落一条站内通知，由顶栏未读数兜住。
--     type/biz_type/biz_id 做成通用结构，后续交易、举报、审核通知都能复用。
-- ============================================================
DROP TABLE IF EXISTS `notification`;
CREATE TABLE `notification` (
    `id`         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`    BIGINT       NOT NULL COMMENT '接收人ID',
    `type`       VARCHAR(30)  NOT NULL COMMENT '通知类型: TRADE_URGENCY 等',
    `title`      VARCHAR(100) NOT NULL COMMENT '标题',
    `content`    VARCHAR(255) DEFAULT NULL COMMENT '正文',
    `biz_type`   VARCHAR(20)  DEFAULT NULL COMMENT '关联业务: TRADE/REPORT/PRODUCT',
    `biz_id`     BIGINT       DEFAULT NULL COMMENT '关联业务ID，前端据此跳转',
    `read_at`    DATETIME     DEFAULT NULL COMMENT '已读时间，NULL=未读',
    `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_read` (`user_id`, `read_at`, `created_at`),
    KEY `idx_biz` (`biz_type`, `biz_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内通知表';

-- ============================================================
-- 15. 卖家收款方式表
--     二手交易的钱在买卖双方之间走，平台只中转账号并留痕。
--     账号属于敏感数据：列表接口一律脱敏，完整账号只在交易进入 RESERVED 后
--     对该笔交易的买家展示，且每次查看都写 payment_account_view_log。
-- ============================================================
DROP TABLE IF EXISTS `user_payment_account`;
CREATE TABLE `user_payment_account` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`      BIGINT       NOT NULL COMMENT '账号所有人（收款方）',
    `channel`      VARCHAR(20)  NOT NULL COMMENT '渠道: ALIPAY/WECHAT/BANK/OTHER',
    `account_no`   VARCHAR(100) NOT NULL COMMENT '收款账号，展示时脱敏',
    `account_name` VARCHAR(50)  NOT NULL COMMENT '户名，买家转账前核对',
    `is_default`   TINYINT      NOT NULL DEFAULT 0 COMMENT '是否默认收款方式',
    `status`       TINYINT      NOT NULL DEFAULT 1 COMMENT '状态: 1=启用, 0=停用',
    `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_status` (`user_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='卖家收款方式表';

-- ============================================================
-- 16. 交易支付记录表
--     一笔交易可以有多笔支付（定金 → 尾款），因此独立成表而不是 trade 上的字段。
--     平台走「模拟担保」形态：不代收资金，但完整记录支付声明、收款确认与退款登记，
--     交易完成的前提是已确认支付金额合计不少于成交价。
-- ============================================================
DROP TABLE IF EXISTS `trade_payment`;
CREATE TABLE `trade_payment` (
    `id`                     BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    `trade_id`               BIGINT        NOT NULL COMMENT '交易ID',
    `payer_id`               BIGINT        NOT NULL COMMENT '付款方用户ID',
    `payee_id`               BIGINT        NOT NULL COMMENT '收款方用户ID',
    `pay_type`               VARCHAR(20)   NOT NULL COMMENT '类型: EARNEST=定金/DEPOSIT=订金/BALANCE=尾款/FULL=全款/OTHER',
    `pay_channel`            VARCHAR(20)   NOT NULL COMMENT '渠道: ALIPAY/WECHAT/BANK/OTHER（本项目不接受现金）',
    `amount`                 DECIMAL(10,2) NOT NULL COMMENT '支付金额',
    `third_party_no`         VARCHAR(64)   DEFAULT NULL COMMENT '第三方交易单号（选填，弱校验）',
    `voucher_url`            VARCHAR(255)  DEFAULT NULL COMMENT '支付凭证截图',
    `remark`                 VARCHAR(255)  DEFAULT NULL COMMENT '备注',
    `status`                 VARCHAR(20)   NOT NULL DEFAULT 'ESCROWED' COMMENT 'DECLARED=已声明/ESCROWED=担保中/REFUND_REQUESTED=退款待确认/REFUNDED=已退款/RELEASED=已放款',
    `declared_at`            DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '付款方声明时间',
    `confirmed_at`           DATETIME      DEFAULT NULL COMMENT '收款方确认时间',
    `confirmed_by`           BIGINT        DEFAULT NULL COMMENT '确认收款的用户ID',
    `refund_requested_by`    BIGINT        DEFAULT NULL COMMENT '发起退款登记的用户ID',
    `refund_requested_at`    DATETIME      DEFAULT NULL COMMENT '退款登记时间',
    `refund_reason`          VARCHAR(255)  DEFAULT NULL COMMENT '退款申请原因',
    `refund_rejected_at`     DATETIME      DEFAULT NULL COMMENT '卖家拒绝退款的时间',
    `refund_rejected_reason` VARCHAR(255)  DEFAULT NULL COMMENT '拒绝退款的理由',
    `refunded_at`            DATETIME      DEFAULT NULL COMMENT '退款确认时间',
    `created_at`             DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`             DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_trade_status` (`trade_id`, `status`),
    KEY `idx_payer` (`payer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='交易支付记录表';

-- ============================================================
-- 17. 平台服务费台账表
--     平台对每笔成交按成交额收费（本项目不接受现金交易，无免收情形），用于覆盖担保与争议协助成本。
--     平台不接触资金，因此这里只记应付与结算状态，不做钱包余额。
--     服务费在交易进入 COMPLETED 时生成；取消/过期不生成。
-- ============================================================
DROP TABLE IF EXISTS `trade_fee`;
CREATE TABLE `trade_fee` (
    `id`          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    `trade_id`    BIGINT        NOT NULL COMMENT '交易ID',
    `seller_id`   BIGINT        NOT NULL COMMENT '收费对象（卖家）',
    `base_amount` DECIMAL(10,2) NOT NULL COMMENT '计费基数＝成交价快照',
    `rate`        DECIMAL(6,4)  NOT NULL COMMENT '费率，如 0.0100',
    `fee_amount`  DECIMAL(10,2) NOT NULL COMMENT '服务费金额（含最低与封顶）',
    `pay_channel` VARCHAR(20)   DEFAULT NULL COMMENT '交易实际采用的支付渠道',
    `status`      VARCHAR(20)   NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING=待结算/SETTLED=已结算/WAIVED=已免收',
    `created_at`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '生成时间',
    `settled_at`  DATETIME      DEFAULT NULL COMMENT '结算时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_trade` (`trade_id`),
    KEY `idx_status_created` (`status`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='平台服务费台账表';

-- ============================================================
-- 18. 收款账号查看留痕表
--     纠纷发生时，"谁在什么时候看过完整收款账号"是重要证据，因此一次一记。
-- ============================================================
DROP TABLE IF EXISTS `payment_account_view_log`;
CREATE TABLE `payment_account_view_log` (
    `id`         BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    `account_id` BIGINT   NOT NULL COMMENT '被查看的收款账号ID',
    `trade_id`   BIGINT   NOT NULL COMMENT '在哪个交易里查看',
    `viewer_id`  BIGINT   NOT NULL COMMENT '查看人ID',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '查看时间',
    PRIMARY KEY (`id`),
    KEY `idx_trade` (`trade_id`),
    KEY `idx_viewer` (`viewer_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收款账号查看留痕表';

-- ============================================================
-- 19. 管理员争议裁决留痕表
--     退货协商超时（NEEDS_MANUAL）等争议由管理员裁决：
--     判定退款成立 / 不成立 / 退回继续协商，并记录裁定金额与理由。
--     同一争议可多次处理，因此独立成表保留完整历史。
-- ============================================================
DROP TABLE IF EXISTS `trade_dispute_resolution`;
CREATE TABLE `trade_dispute_resolution` (
    `id`                   BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    `trade_id`             BIGINT        NOT NULL COMMENT '交易ID',
    `handler_id`           BIGINT        NOT NULL COMMENT '处理人（管理员）ID',
    `conclusion`           VARCHAR(30)   NOT NULL COMMENT '结论: REFUND_APPROVED/REFUND_REJECTED/BACK_TO_NEGOTIATION',
    `refund_amount`        DECIMAL(10,2) DEFAULT NULL COMMENT '裁定退款金额，可小于成交价',
    `reason`               VARCHAR(500)  NOT NULL COMMENT '裁定理由',
    `extra_action`         VARCHAR(30)   DEFAULT NULL COMMENT '附加处置: NONE/DISABLE_BUYER/DISABLE_SELLER',
    `refund_status_before` VARCHAR(20)   DEFAULT NULL COMMENT '处理前的退货状态',
    `refund_status_after`  VARCHAR(20)   DEFAULT NULL COMMENT '处理后的退货状态',
    `created_at`           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '处理时间',
    PRIMARY KEY (`id`),
    KEY `idx_trade` (`trade_id`, `created_at`),
    KEY `idx_handler` (`handler_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理员争议裁决留痕表';

-- ============================================================
-- 当面交割验证：把"双方各自的确认声明"升级为"双方共同参与、
-- 只可能发生在现场的事件"（SRS 交割留痕）。
-- 动因：当面交易没有物流单号，仅凭 buyer_confirmed / seller_confirmed
-- 两个声明字段无法区分"卖家谎称已交付"与"买家谎称未收到"，
-- 双方陈述对称时管理员无从裁定。
-- 设计：
--   1. 卖家出 6 位一次性码，**只存 BCrypt 哈希**，明文仅在出码响应里返回一次；
--   2. 买家只有当面拿到码才能核销，核销记录即"交割已发生"的客观凭据；
--   3. failed_attempts 限制穷举（6 位码空间 90 万种）；
--   4. UNIQUE(trade_id) 保证一个交易只有一条有效记录，重新出码走
--      code_version 递增 + 覆盖哈希，旧码立即失效。
-- ============================================================
DROP TABLE IF EXISTS `trade_handover`;
CREATE TABLE `trade_handover` (
    `id`               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    `trade_id`         BIGINT        NOT NULL COMMENT '交易ID',
    `code_hash`        VARCHAR(100)  NOT NULL COMMENT '交割码的 BCrypt 哈希，绝不存明文',
    `code_version`     INT           NOT NULL DEFAULT 1 COMMENT '码版本，重新生成时递增使旧码失效',
    `generated_by`     BIGINT        NOT NULL COMMENT '出码方（卖家）ID',
    `generated_at`     DATETIME      NOT NULL COMMENT '出码时间',
    `redeemed_by`      BIGINT        DEFAULT NULL COMMENT '核销方（买家）ID，未核销为 NULL',
    `redeemed_at`      DATETIME      DEFAULT NULL COMMENT '核销时间',
    `redeem_lat`       DECIMAL(10,7) DEFAULT NULL COMMENT '核销时上报纬度，用于事后交叉验证',
    `redeem_lng`       DECIMAL(10,7) DEFAULT NULL COMMENT '核销时上报经度',
    `buyer_remark`     VARCHAR(200)  DEFAULT NULL COMMENT '买家核销备注，如"已当面验货"',
    `photo_urls`       VARCHAR(1000) DEFAULT NULL COMMENT '交接照片 JSON 数组，最多 3 张',
    `failed_attempts`  INT           NOT NULL DEFAULT 0 COMMENT '核销失败次数，超过上限锁定该码',
    `status`           VARCHAR(20)   NOT NULL DEFAULT 'ISSUED' COMMENT 'ISSUED/REDEEMED/CANCELLED',
    `created_at`       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_trade` (`trade_id`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='当面交割验证记录（出码与核销留痕）';

-- ============================================================
-- 初始数据：商品分类（SRS 26 的 7 个初始分类）
-- ============================================================
INSERT INTO `category` (`name`, `sort`, `status`) VALUES
('数码产品', 1, 1),
('书籍教材', 2, 1),
('生活用品', 3, 1),
('服装鞋包', 4, 1),
('运动用品', 5, 1),
('学习用品', 6, 1),
('其他',     7, 1);

-- ============================================================
-- 初始数据：校园公共交易点（SRS 15 / 计划书 5.1）
-- 优先推荐公共区域
-- ============================================================
INSERT INTO `campus_trade_location` (`campus`, `area`, `name`, `description`, `sort`, `status`) VALUES
('主校区', '教学区', '图书馆一楼',   '人流量大，全天开放，推荐首选',           1, 1),
('主校区', '教学区', '学生事务中心', '工作日 8:30-17:30 有工作人员在场',      2, 1),
('主校区', '生活区', '食堂一楼',     '用餐时段人多，适合中午交易',             3, 1),
('主校区', '生活区', '体育馆入口',   '傍晚人流较多，适合课后交易',             4, 1),
('主校区', '校门',   '学校南门',     '临近快递点与商业街，白天人多',           5, 1),
('主校区', '校门',   '学校北门',     '临近宿舍区，适合大件物品交易',           6, 1);

-- ============================================================
-- 初始数据：账号
-- 三个账号密码均为 admin123（下方为同一份 BCrypt 密文）
--   admin     管理员，用于商品审核
--   studentA  学生A，演示卖家
--   studentB  学生B，演示买家
-- 预置这三个账号是为了直接跑通计划书 22 的答辩演示，无需每次手动注册。
-- ============================================================
INSERT INTO `user` (`username`, `password`, `nickname`, `role`, `status`) VALUES
('admin',    '$2a$10$wqa0oL.3DekG3N.c1j48NON.rJ.baU7WTt0nLonc3mVTkJMUhzYLy', '管理员', 'ADMIN', 1),
('studentA', '$2a$10$wqa0oL.3DekG3N.c1j48NON.rJ.baU7WTt0nLonc3mVTkJMUhzYLy', '学生A',  'USER',  1),
('studentB', '$2a$10$wqa0oL.3DekG3N.c1j48NON.rJ.baU7WTt0nLonc3mVTkJMUhzYLy', '学生B',  'USER',  1);

-- ============================================================
-- 增量升级：已经有数据的库不要重新执行上面的 DROP/CREATE，
-- 按需执行下面几条 ALTER 即可（用 SHOW COLUMNS / SHOW INDEX 先确认是否已存在）。
-- ============================================================

-- 1) 审核退回的修改意见（v1.1 引入；建表语句里已包含，老库需要补这一列）
-- ALTER TABLE `product`
--     ADD COLUMN `reject_advice` VARCHAR(500) DEFAULT NULL COMMENT '审核退回修改意见' AFTER `reject_reason`;

-- 2) 进行中交易的唯一键（防"同一买家并发对同一商品发起交易"落多条）
--    生成列对终态取 NULL，唯一索引不约束 NULL，所以只约束进行中的交易；
--    历史上已经存在的重复进行中交易需要先清理，否则这条 ALTER 会失败。
-- ALTER TABLE `trade`
--     ADD COLUMN `active_key` VARCHAR(64) GENERATED ALWAYS AS (
--         CASE WHEN `status` IN ('COMPLETED','CANCELLED','EXPIRED','REJECTED')
--              THEN NULL
--              ELSE CONCAT(`product_id`, '-', `buyer_id`)
--         END) STORED COMMENT '进行中交易的唯一键，终态为 NULL',
--     ADD UNIQUE KEY `uk_active_trade` (`active_key`);

-- 3) 令牌版本（改密码 / 退出登录后让旧 token 立即失效）
-- ALTER TABLE `user`
--     ADD COLUMN `token_version` INT NOT NULL DEFAULT 0
--     COMMENT '令牌版本：改密码/退出登录时自增，使旧 token 失效' AFTER `status`;

-- 4) 商品搜索的全文索引（关键词检索从"标题模糊匹配"改为"标题+描述全文检索"）
--    用 ngram 分词器以支持中文。注意：ngram_token_size 默认为 2，
--    因此单字关键词走不了这个索引，服务层会自动退回 LIKE（见 ProductServiceImpl）。
-- ALTER TABLE `product`
--     ADD FULLTEXT INDEX `ft_product_search` (`title`, `description`) WITH PARSER ngram;

-- 5) 移除现金交易（本项目不接受现金支付）
--    删掉"现金免责提示"的留痕列；支付渠道枚举同步去掉 CASH。
--    执行前确认库里没有现金流水：
--      SELECT COUNT(*) FROM trade_payment WHERE pay_channel = 'CASH';   -- 应为 0
-- ALTER TABLE `trade_payment`
--     DROP COLUMN `cash_disclaimer_agreed`;

-- 6) 当面交割验证（本次新增）：老库需要补建这张表。
--    建表语句与上面第 490 行附近的 CREATE TABLE `trade_handover` 完全一致，
--    直接复制执行即可；新库执行完整的 campus.sql 会自动包含。
--
--    注意：加上这张表之后，**交易完成多了一道硬门槛**——
--    必须存在一条 status='REDEEMED' 的交割记录，否则
--    （a）双方点"确认收货/确认交付"会被拒绝，
--    （b）超时自动确认收货也不再放款，交易按超时释放商品。
--    因此存量"进行中"的交易需要人工确认：要么双方补做一次交割核销，
--    要么由管理员按争议流程裁决。历史已完成交易不受影响（它们不满足完成判定不再执行）。

-- 7) 履约与争议统计（识别惯犯）：老库需要补这三列。
--    单笔争议往往证不出谁在撒谎，只有把历史摊开才看得出模式，
--    所以争议证据包会一并返回双方的未履约次数与败诉次数。
-- ALTER TABLE `user`
--     ADD COLUMN `no_show_count`       INT NOT NULL DEFAULT 0 COMMENT '被裁定未履约的累计次数' AFTER `token_version`,
--     ADD COLUMN `dispute_total_count` INT NOT NULL DEFAULT 0 COMMENT '累计参与争议次数' AFTER `no_show_count`,
--     ADD COLUMN `dispute_lost_count`  INT NOT NULL DEFAULT 0 COMMENT '累计争议败诉次数' AFTER `dispute_total_count`;
