-- ============================================================
-- CampusTrade 演示数据（可选）
--
-- 用途：答辩/演示前给平台补充同类商品样本，让以下功能有数据可看：
--   1. AI 价格参考的平台统计口径（同类目样本少于 4 件时会退化成极值区间）
--   2. 管理仪表盘的「每日新增商品」「商品分类占比」
--   3. 管理端商品审核队列（含待审核与已退回两种状态）
--
-- 特征：
--   - 所有商品标题以「演示：」开头，便于一键清理（见文件末尾）
--   - 卖家固定为 studentA（id=2）与 studentB（id=3）
--   - 创建时间散布在最近 14 天内，使每日新增商品折线有数据
--   - 不涉及交易、支付、评价等有状态机约束的数据，纯商品记录，可安全删除
--
-- 执行：mysql -u root -p campus_second_hand < backend/database/demo-data.sql
-- ============================================================

INSERT INTO `product`
(`user_id`, `category_id`, `title`, `description`, `price`, `condition`, `usage_duration`,
 `defect_description`, `accessory_description`, `original_package`, `negotiable`,
 `campus_id`, `location_text`, `status`, `reject_reason`, `reject_advice`, `view_count`, `created_at`)
VALUES
-- 数码产品（category_id = 1）
(2, 1, '演示：iPad Air 4 64G 深空灰', '自用平板，日常看网课记笔记，屏幕无划痕。', 2200.00, '9成新', '用了两年',
 '背板有一处轻微磕碰，不影响使用。', '原装充电头 + 数据线', 1, 1, 1, '图书馆一楼', 'ON_SALE', NULL, NULL, 36, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(3, 1, '演示：罗技 MX Master 3S 鼠标', '手感很好，换新款所以出。', 380.00, '95新', '用了半年',
 NULL, '接收器 + Type-C 线', 1, 1, 2, '学生事务中心', 'ON_SALE', NULL, NULL, 24, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(2, 1, '演示：Kindle Paperwhite 4 8G', '看小说用的，闲置了。', 420.00, '8成新', '用了三年',
 '屏幕右下角有一处亮点，不影响阅读。', '保护套', 0, 1, 3, '食堂一楼', 'ON_SALE', NULL, NULL, 18, DATE_SUB(NOW(), INTERVAL 4 DAY)),
(3, 1, '演示：小米蓝牙音箱', '中奖得的，未拆封。', 129.00, '全新', '未使用',
 NULL, '原装包装盒', 1, 0, 4, '体育馆入口', 'ON_SALE', NULL, NULL, 12, DATE_SUB(NOW(), INTERVAL 6 DAY)),
(2, 1, '演示：罗技 K380 蓝牙键盘', '宿舍用了一段时间，功能正常。', 150.00, '9成新', '用了一年',
 NULL, '原装包装', 1, 1, 1, '图书馆一楼', 'ON_SALE', NULL, NULL, 9, DATE_SUB(NOW(), INTERVAL 9 DAY)),

-- 书籍教材（category_id = 2）
(3, 2, '演示：高等数学 上下册（同济第七版）', '考研用书，重点章节有笔记。', 35.00, '9成新', '用了一学期',
 '书页有少量笔记与划线。', NULL, 0, 1, 1, '图书馆一楼', 'ON_SALE', NULL, NULL, 41, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(2, 2, '演示：线性代数 第六版', '课本，几乎全新。', 18.00, '95新', '用了一学期',
 NULL, NULL, 0, 1, 2, '学生事务中心', 'ON_SALE', NULL, NULL, 27, DATE_SUB(NOW(), INTERVAL 3 DAY)),
(3, 2, '演示：考研英语真题（近十年）', '做过一部分题，答案完整。', 45.00, '8成新', '用了半年',
 '有做题痕迹，不影响使用。', NULL, 0, 1, 3, '食堂一楼', 'ON_SALE', NULL, NULL, 33, DATE_SUB(NOW(), INTERVAL 5 DAY)),
(2, 2, '演示：数据结构（C 语言版）', '教材，字迹工整。', 28.00, '9成新', '用了一学期',
 NULL, NULL, 0, 1, 1, '图书馆一楼', 'PENDING', NULL, NULL, 5, DATE_SUB(NOW(), INTERVAL 7 DAY)),

-- 生活用品（category_id = 3）
(3, 3, '演示：宿舍小台灯（三档亮度）', '护眼台灯，搬宿舍出。', 39.00, '95新', '用了半年',
 NULL, '原装电源线', 1, 1, 2, '学生事务中心', 'ON_SALE', NULL, NULL, 30, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(2, 3, '演示：迷你电煮锅 1.2L', '宿舍煮面用，功率不大。', 65.00, '9成新', '用了两学期',
 '锅底有轻微使用痕迹。', '电源线 + 说明书', 0, 1, 3, '食堂一楼', 'ON_SALE', NULL, NULL, 22, DATE_SUB(NOW(), INTERVAL 4 DAY)),
(3, 3, '演示：加湿器 300ml', '冬天用的，今年沒怎么开。', 25.00, '8成新', '用了两学期',
 NULL, '数据线', 0, 1, 4, '体育馆入口', 'ON_SALE', NULL, NULL, 15, DATE_SUB(NOW(), INTERVAL 8 DAY)),

-- 服装鞋包（category_id = 4）
(2, 4, '演示：优衣库连帽卫衣 L 码', '买大了一直没怎么穿。', 79.00, '9成新', '穿过几次',
 NULL, NULL, 0, 1, 5, '学校南门', 'ON_SALE', NULL, NULL, 20, DATE_SUB(NOW(), INTERVAL 3 DAY)),
(3, 4, '演示：帆布双肩包', '装得下 15.6 寸笔记本。', 55.00, '95新', '用了半年',
 NULL, NULL, 0, 1, 6, '学校北门', 'ON_SALE', NULL, NULL, 17, DATE_SUB(NOW(), INTERVAL 6 DAY)),
-- 以下 8 件带实拍封面图（图片随仓库提供，见 backend/uploads/demo-clothing-*.jpg）
(2, 4, '演示：夏季碎花连衣裙（M 码）', '只穿过两次，尺码不合所以出。', 45.00, '9成新', '用过一季',
 NULL, '同款备用纽扣', 0, 1, 1, '图书馆一楼', 'ON_SALE', NULL, NULL, 22, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(3, 4, '演示：黑色细跟鞋 37 码', '答辩穿过一次，鞋底几乎无磨损。', 60.00, '95新', '穿过两次',
 NULL, '原装鞋盒', 1, 1, 2, '学生事务中心', 'ON_SALE', NULL, NULL, 15, DATE_SUB(NOW(), INTERVAL 3 DAY)),
(2, 4, '演示：直筒休闲长裤（男 L）', '洗过两次，无破损。', 35.00, '9成新', '用了半年',
 '裤脚有轻微磨白。', NULL, 0, 1, 3, '食堂一楼', 'ON_SALE', NULL, NULL, 11, DATE_SUB(NOW(), INTERVAL 5 DAY)),
(3, 4, '演示：白色长袖衬衫（女 M）', '面试买的，之后一直闲置。', 30.00, '95新', '用了半年',
 NULL, NULL, 0, 1, 4, '体育馆入口', 'ON_SALE', NULL, NULL, 28, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(2, 4, '演示：白色帆布鞋 40 码', '刷洗过，鞋面干净。', 80.00, '9成新', '用了两年',
 '鞋边有轻微泛黄。', NULL, 0, 1, 5, '学校南门', 'ON_SALE', NULL, NULL, 19, DATE_SUB(NOW(), INTERVAL 6 DAY)),
(3, 4, '演示：灰色 A 字半身裙（S 码）', '版型好，适合通勤。', 28.00, '95新', '用过一季',
 NULL, NULL, 0, 1, 6, '学校北门', 'ON_SALE', NULL, NULL, 9, DATE_SUB(NOW(), INTERVAL 8 DAY)),
(2, 4, '演示：纯棉短袖 T 恤（男 XL，待审核）', '买大了一码，全新未穿。', 20.00, '全新', '未使用',
 NULL, '原包装袋', 1, 0, 1, '图书馆一楼', 'PENDING', NULL, NULL, 2, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(3, 4, '演示：黑色小皮鞋 38 码（已退回）', '码数偏小，想转出。', 55.00, '8成新', '用了两年',
 '鞋头有轻微褶皱。', NULL, 0, 1, NULL, NULL, 'REJECTED',
 '当前图片与描述不符，无法核实实物成色',
 '请补充鞋底与鞋头的实拍图，并在描述中写明实际码数与磨损情况后重新提交', 3, DATE_SUB(NOW(), INTERVAL 2 DAY)),

-- 运动用品（category_id = 5）
(2, 5, '演示：捷安特通勤自行车', '毕业出，车况良好，已保养。', 320.00, '8成新', '骑了两年',
 '车架有掉漆，车锁一并送。', '车锁 + 打气筒', 0, 1, 5, '学校南门', 'ON_SALE', NULL, NULL, 48, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(3, 5, '演示：李宁羽毛球拍（含手胶）', '打了几次，换拍出。', 95.00, '9成新', '用了半年',
 NULL, '拍套', 0, 1, 4, '体育馆入口', 'ON_SALE', NULL, NULL, 26, DATE_SUB(NOW(), INTERVAL 5 DAY)),
(2, 5, '演示：瑜伽垫 8mm', '买来没用几次。', 45.00, '95新', '用过几次',
 NULL, '收纳带', 1, 1, 3, '食堂一楼', 'ON_SALE', NULL, NULL, 14, DATE_SUB(NOW(), INTERVAL 7 DAY)),
(3, 5, '演示：斯伯丁 7 号篮球', '室外场打过，气足。', 60.00, '9成新', '用了一学期',
 NULL, NULL, 0, 1, 4, '体育馆入口', 'ON_SALE', NULL, NULL, 11, DATE_SUB(NOW(), INTERVAL 10 DAY)),

-- 学习用品（category_id = 6）
(2, 6, '演示：卡西欧 fx-991 计算器', '考试指定型号，功能正常。', 85.00, '9成新', '用了两年',
 NULL, '保护盖', 1, 1, 1, '图书馆一楼', 'ON_SALE', NULL, NULL, 29, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(3, 6, '演示：A4 素描本 + 铅笔套装', '全新未拆。', 30.00, '全新', '未使用',
 NULL, '原装封装', 1, 0, 2, '学生事务中心', 'ON_SALE', NULL, NULL, 8, DATE_SUB(NOW(), INTERVAL 8 DAY)),
(2, 6, '演示：四级词汇书（乱序版）', '背单词用，写了部分笔记。', 25.00, '95新', '用了半年',
 NULL, NULL, 0, 1, 1, '图书馆一楼', 'ON_SALE', NULL, NULL, 19, DATE_SUB(NOW(), INTERVAL 11 DAY)),

-- 其他（category_id = 7）
(3, 7, '演示：折叠小桌板', '床上用的小桌子，很稳。', 40.00, '9成新', '用了一学期',
 NULL, NULL, 0, 1, 3, '食堂一楼', 'ON_SALE', NULL, NULL, 13, DATE_SUB(NOW(), INTERVAL 4 DAY)),

-- 待审核与已退回（供管理端审核演示）
(2, 7, '演示：自动长柄雨伞（待审核）', '买多了，全新未用。', 20.00, '全新', '未使用',
 NULL, NULL, 1, 0, 5, '学校南门', 'PENDING', NULL, NULL, 2, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(3, 3, '演示：桌面收纳盒（待审核）', '分类收纳用，闲置。', 15.00, '9成新', '用了一学期',
 NULL, NULL, 0, 1, NULL, NULL, 'PENDING', NULL, NULL, 1, NOW()),
(2, 1, '演示：旧款蓝牙耳机（已退回）', '音质一般。', 60.00, '7成新及以下', '用了三年',
 NULL, NULL, 0, 1, NULL, NULL, 'REJECTED',
 '商品图片与描述不符，无法核实实物成色',
 '请补充实拍图，并在描述中注明使用时长、电池续航与瑕疵情况后重新提交', 4, DATE_SUB(NOW(), INTERVAL 2 DAY));

-- 卖家视角的信用数据无法用脚本生成（评价必须来自真实完成交易的买家），
-- 如需演示信用与评价，请用 studentB 走完一笔交易后评价 studentA。

-- ============================================================
-- 网络图片补充的商品（数码 / 书籍 / 生活 / 运动 / 学习）
--   图片通过 Openverse 公开检索获取，均允许商用（CC BY / CC BY-SA），
--   来源、作者与许可见 backend/database/demo-images-sources.md。
-- ============================================================
INSERT INTO `product`
(`user_id`, `category_id`, `title`, `description`, `price`, `condition`, `usage_duration`,
 `defect_description`, `accessory_description`, `original_package`, `negotiable`,
 `campus_id`, `location_text`, `status`, `reject_reason`, `reject_advice`, `view_count`, `created_at`)
VALUES
-- 数码产品（category_id = 1）
(2, 1, '演示：入耳式蓝牙耳机', '换手机后闲置，音质正常。', 89.00, '9成新', '用了半年',
 NULL, '充电盒 + 备用耳塞', 1, 1, 1, '图书馆一楼', 'ON_SALE', NULL, NULL, 21, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(3, 1, '演示：10000mAh 移动电源', '容量大，支持双向快充。', 65.00, '95新', '用了三个月',
 NULL, '数据线', 0, 1, 2, '学生事务中心', 'PENDING', NULL, NULL, 4, DATE_SUB(NOW(), INTERVAL 2 DAY)),

-- 书籍教材（category_id = 2）
(2, 2, '演示：专业课教材（附笔记）', '重点章节有笔记，适合复习。', 32.00, '9成新', '用了一学期',
 '书页有少量笔记与划线。', NULL, 0, 1, 3, '食堂一楼', 'ON_SALE', NULL, NULL, 26, DATE_SUB(NOW(), INTERVAL 3 DAY)),
(3, 2, '演示：英汉双解词典', '查词用，书脊完好。', 40.00, '95新', '用了两年',
 NULL, NULL, 0, 1, 4, '体育馆入口', 'ON_SALE', NULL, NULL, 14, DATE_SUB(NOW(), INTERVAL 5 DAY)),

-- 生活用品（category_id = 3）
(2, 3, '演示：宿舍护眼台灯', '三档色温，亮度可调。', 55.00, '9成新', '用了一学期',
 NULL, '原装电源线', 1, 1, 5, '学校南门', 'ON_SALE', NULL, NULL, 33, DATE_SUB(NOW(), INTERVAL 4 DAY)),
(3, 3, '演示：不锈钢保温杯', '保温效果好，无异味。', 45.00, '95新', '用了半年',
 '杯底有轻微磕碰。', NULL, 0, 1, 6, '学校北门', 'ON_SALE', NULL, NULL, 18, DATE_SUB(NOW(), INTERVAL 6 DAY)),
(2, 3, '演示：抽屉式收纳箱', '宿舍收纳用，抽出顺畅。', 38.00, '9成新', '用了两年',
 NULL, NULL, 0, 1, 1, '图书馆一楼', 'ON_SALE', NULL, NULL, 12, DATE_SUB(NOW(), INTERVAL 9 DAY)),

-- 运动用品（category_id = 5）
(3, 5, '演示：篮球（7 号）', '打过几次，气密性好。', 70.00, '9成新', '用了半年',
 NULL, '球针', 0, 1, 4, '体育馆入口', 'ON_SALE', NULL, NULL, 24, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(2, 5, '演示：跳绳（健身款）', '计数器正常，绳长可调。', 15.00, '95新', '用过几次',
 NULL, NULL, 0, 1, 5, '学校南门', 'ON_SALE', NULL, NULL, 8, DATE_SUB(NOW(), INTERVAL 7 DAY)),
(3, 5, '演示：包胶哑铃（单只 10kg）', '练手臂用，包胶无破损。', 60.00, '9成新', '用了一年',
 '侧面有轻微划痕。', NULL, 0, 1, 6, '学校北门', 'ON_SALE', NULL, NULL, 16, DATE_SUB(NOW(), INTERVAL 11 DAY)),

-- 学习用品（category_id = 6）
(2, 6, '演示：几何绘图仪器套装', '含圆规、分规与直尺。', 22.00, '9成新', '用了一学期',
 NULL, '收纳铁盒', 1, 1, 1, '图书馆一楼', 'ON_SALE', NULL, NULL, 10, DATE_SUB(NOW(), INTERVAL 12 DAY)),
(3, 6, '演示：螺旋线圈笔记本', '没写过几页，纸张干净。', 12.00, '95新', '用过几次',
 NULL, NULL, 0, 0, 2, '学生事务中心', 'ON_SALE', NULL, NULL, 7, DATE_SUB(NOW(), INTERVAL 13 DAY));

INSERT INTO `product_image` (`product_id`, `image_url`, `sort`)
SELECT `id`, '/uploads/demo-headphones.jpg', 0  FROM `product` WHERE `title` = '演示：入耳式蓝牙耳机'
UNION ALL SELECT `id`, '/uploads/demo-powerbank.jpg', 0   FROM `product` WHERE `title` = '演示：10000mAh 移动电源'
UNION ALL SELECT `id`, '/uploads/demo-textbook.jpg', 0    FROM `product` WHERE `title` = '演示：专业课教材（附笔记）'
UNION ALL SELECT `id`, '/uploads/demo-dictionary.jpg', 0  FROM `product` WHERE `title` = '演示：英汉双解词典'
UNION ALL SELECT `id`, '/uploads/demo-desklamp.jpg', 0    FROM `product` WHERE `title` = '演示：宿舍护眼台灯'
UNION ALL SELECT `id`, '/uploads/demo-thermos.jpg', 0     FROM `product` WHERE `title` = '演示：不锈钢保温杯'
UNION ALL SELECT `id`, '/uploads/demo-storagebox.jpg', 0  FROM `product` WHERE `title` = '演示：抽屉式收纳箱'
UNION ALL SELECT `id`, '/uploads/demo-basketball.jpg', 0  FROM `product` WHERE `title` = '演示：篮球（7 号）'
UNION ALL SELECT `id`, '/uploads/demo-jumprope.jpg', 0    FROM `product` WHERE `title` = '演示：跳绳（健身款）'
UNION ALL SELECT `id`, '/uploads/demo-dumbbell.jpg', 0    FROM `product` WHERE `title` = '演示：包胶哑铃（单只 10kg）'
UNION ALL SELECT `id`, '/uploads/demo-geometryset.jpg', 0 FROM `product` WHERE `title` = '演示：几何绘图仪器套装'
UNION ALL SELECT `id`, '/uploads/demo-notebook.jpg', 0    FROM `product` WHERE `title` = '演示：螺旋线圈笔记本';

-- ============================================================
-- 商品封面图
--   上面 8 件服装鞋包商品的实拍图随仓库提供（backend/uploads/demo-clothing-*.jpg），
--   这里按标题回填 product_image，sort=0 即封面。
--   图片走 /uploads/** 静态映射，和用户上传的图片同一套访问方式，
--   因此 AI 图片识别（要求 /uploads/ 前缀）也能直接对这些商品使用。
--   注意：图片文件必须先在 backend/uploads/ 下存在，否则页面会显示裂图。
-- ============================================================
INSERT INTO `product_image` (`product_id`, `image_url`, `sort`)
SELECT `id`, '/uploads/demo-clothing-dress.jpg', 0   FROM `product` WHERE `title` = '演示：夏季碎花连衣裙（M 码）'
UNION ALL SELECT `id`, '/uploads/demo-clothing-heels.jpg', 0   FROM `product` WHERE `title` = '演示：黑色细跟鞋 37 码'
UNION ALL SELECT `id`, '/uploads/demo-clothing-pants.jpg', 0   FROM `product` WHERE `title` = '演示：直筒休闲长裤（男 L）'
UNION ALL SELECT `id`, '/uploads/demo-clothing-shirt.jpg', 0   FROM `product` WHERE `title` = '演示：白色长袖衬衫（女 M）'
UNION ALL SELECT `id`, '/uploads/demo-clothing-sneaker.jpg', 0 FROM `product` WHERE `title` = '演示：白色帆布鞋 40 码'
UNION ALL SELECT `id`, '/uploads/demo-clothing-skirt.jpg', 0   FROM `product` WHERE `title` = '演示：灰色 A 字半身裙（S 码）'
UNION ALL SELECT `id`, '/uploads/demo-clothing-tshirt.jpg', 0  FROM `product` WHERE `title` = '演示：纯棉短袖 T 恤（男 XL，待审核）'
UNION ALL SELECT `id`, '/uploads/demo-clothing-shoe.jpg', 0    FROM `product` WHERE `title` = '演示：黑色小皮鞋 38 码（已退回）';

-- ============================================================
-- 清理演示数据（需要时执行）
-- DELETE pi FROM product_image pi JOIN product p ON p.id = pi.product_id WHERE p.title LIKE '演示：%';
-- DELETE FROM product WHERE title LIKE '演示：%';
-- ============================================================

-- ============================================================
-- 其余演示商品的封面图（与 backend/uploads/demo-*.jpg 对应）
-- 之前只有服装鞋包与 12 张基础图；这里补齐全部演示商品的封面，
-- 使 fresh clone 执行 campus.sql + demo-data.sql 后图片即可显示。
-- ============================================================
INSERT INTO `product_image` (`product_id`, `image_url`, `sort`)
SELECT `id`, '/uploads/demo-tablet.jpg', 0 FROM `product` WHERE `title` = '演示：iPad Air 4 64G 深空灰' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-mouse.jpg', 0 FROM `product` WHERE `title` = '演示：罗技 MX Master 3S 鼠标' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-ereader.jpg', 0 FROM `product` WHERE `title` = '演示：Kindle Paperwhite 4 8G' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-speaker.jpg', 0 FROM `product` WHERE `title` = '演示：小米蓝牙音箱' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-keyboard2.jpg', 0 FROM `product` WHERE `title` = '演示：罗技 K380 蓝牙键盘' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-textbook.jpg', 0 FROM `product` WHERE `title` = '演示：高等数学 上下册（同济第七版）' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-textbook.jpg', 0 FROM `product` WHERE `title` = '演示：线性代数 第六版' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-vocabbook.jpg', 0 FROM `product` WHERE `title` = '演示：考研英语真题（近十年）' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-textbook.jpg', 0 FROM `product` WHERE `title` = '演示：数据结构（C 语言版）' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-desklamp.jpg', 0 FROM `product` WHERE `title` = '演示：宿舍小台灯（三档亮度）' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-kettle.jpg', 0 FROM `product` WHERE `title` = '演示：迷你电煮锅 1.2L' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-humidifier.jpg', 0 FROM `product` WHERE `title` = '演示：加湿器 300ml' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-hoodie.jpg', 0 FROM `product` WHERE `title` = '演示：优衣库连帽卫衣 L 码' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-backpack.jpg', 0 FROM `product` WHERE `title` = '演示：帆布双肩包' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-bike.jpg', 0 FROM `product` WHERE `title` = '演示：捷安特通勤自行车' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-badminton.jpg', 0 FROM `product` WHERE `title` = '演示：李宁羽毛球拍（含手胶）' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-yogamat.jpg', 0 FROM `product` WHERE `title` = '演示：瑜伽垫 8mm' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-basketball.jpg', 0 FROM `product` WHERE `title` = '演示：斯伯丁 7 号篮球' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-calculator.jpg', 0 FROM `product` WHERE `title` = '演示：卡西欧 fx-991 计算器' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-sketchbook.jpg', 0 FROM `product` WHERE `title` = '演示：A4 素描本 + 铅笔套装' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-vocabbook.jpg', 0 FROM `product` WHERE `title` = '演示：四级词汇书（乱序版）' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-foldingtable.jpg', 0 FROM `product` WHERE `title` = '演示：折叠小桌板' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-umbrella.jpg', 0 FROM `product` WHERE `title` = '演示：自动长柄雨伞（待审核）' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-organizer.jpg', 0 FROM `product` WHERE `title` = '演示：桌面收纳盒（待审核）' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0)
UNION ALL SELECT `id`, '/uploads/demo-headphones.jpg', 0 FROM `product` WHERE `title` = '演示：旧款蓝牙耳机（已退回）' AND NOT EXISTS (SELECT 1 FROM `product_image` pi WHERE pi.`product_id` = `product`.`id` AND pi.`sort` = 0);
