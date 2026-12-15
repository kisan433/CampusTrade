package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.campus.common.PageResult;
import com.example.campus.dto.AdminReportQueryRequest;
import com.example.campus.dto.ReportCreateRequest;
import com.example.campus.dto.ReportHandleRequest;
import com.example.campus.entity.Product;
import com.example.campus.entity.Report;
import com.example.campus.entity.SellerRating;
import com.example.campus.entity.Trade;
import com.example.campus.entity.User;
import com.example.campus.enums.ProductStatus;
import com.example.campus.enums.ReportHandleAction;
import com.example.campus.enums.ReportStatus;
import com.example.campus.enums.ReportType;
import com.example.campus.exception.BusinessException;
import com.example.campus.mapper.ProductMapper;
import com.example.campus.mapper.ReportMapper;
import com.example.campus.mapper.SellerRatingMapper;
import com.example.campus.mapper.TradeMapper;
import com.example.campus.mapper.UserMapper;
import com.example.campus.service.ReportService;
import com.example.campus.service.TradeService;
import com.example.campus.vo.ReportVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportServiceImpl extends ServiceImpl<ReportMapper, Report> implements ReportService {

    private static final String ROLE_ADMIN = "ADMIN";
    private static final String RATER_ROLE_SELLER = "SELLER";

    private final ProductMapper productMapper;
    private final TradeMapper tradeMapper;
    private final SellerRatingMapper sellerRatingMapper;
    private final UserMapper userMapper;
    private final TradeService tradeService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createReport(Long reporterId, ReportCreateRequest request) {
        ReportType type = parseType(request.getReportType());

        Report report = new Report();
        report.setReporterId(reporterId);
        report.setReportType(type.name());
        report.setReason(request.getReason());
        report.setDescription(request.getDescription());
        report.setStatus(ReportStatus.PENDING.name());

        // 举报类型必须与目标ID匹配，且目标要真实存在，
        // 否则管理员在阶段11处理时会拿到指向空气的举报单
        switch (type) {
            case PRODUCT -> {
                Long productId = requireTarget(request.getProductId(), "举报商品时必须指定商品");
                if (productMapper.selectById(productId) == null) {
                    throw new BusinessException("被举报的商品不存在");
                }
                report.setProductId(productId);
            }
            case TRADE -> {
                Long tradeId = requireTarget(request.getTradeId(), "举报交易时必须指定交易");
                Trade trade = tradeMapper.selectById(tradeId);
                if (trade == null) {
                    throw new BusinessException("被举报的交易不存在");
                }
                if (!trade.getBuyerId().equals(reporterId) && !trade.getSellerId().equals(reporterId)) {
                    throw new BusinessException("只能举报自己参与的交易");
                }
                report.setTradeId(tradeId);
            }
            case RATING -> {
                Long ratingId = requireTarget(request.getRatingId(), "举报评价时必须指定评价");
                if (sellerRatingMapper.selectById(ratingId) == null) {
                    throw new BusinessException("被举报的评价不存在");
                }
                report.setRatingId(ratingId);
            }
        }

        this.save(report);
        return report.getId();
    }

    // ==================== 管理端（SRS 20 / 24 举报处理） ====================

    @Override
    public PageResult<ReportVO> pageForAdmin(AdminReportQueryRequest query) {
        LambdaQueryWrapper<Report> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StringUtils.hasText(query.getStatus()), Report::getStatus, query.getStatus())
                .eq(StringUtils.hasText(query.getReportType()), Report::getReportType, query.getReportType())
                // 待处理优先，其次按提交时间倒序
                .orderByAsc(Report::getStatus)
                .orderByDesc(Report::getCreatedAt)
                .orderByDesc(Report::getId);

        Page<Report> page = this.page(
                new Page<>(PageResult.normalizeCurrent(query.getCurrent()),
                        PageResult.normalizeSize(query.getSize())),
                wrapper);
        return PageResult.of(page, toReportVOs(page.getRecords()));
    }

    @Override
    public ReportVO getDetailForAdmin(Long reportId) {
        return toReportVOs(List.of(getExistingReport(reportId))).get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handle(Long reportId, Long handlerId, ReportHandleRequest request) {
        Report report = getExistingReport(reportId);
        ReportStatus status = parseStatus(report.getStatus());
        if (status == null || status.isClosed()) {
            throw new BusinessException("该举报已处理，不能重复处理");
        }

        ReportHandleAction action = parseAction(request.getAction());
        boolean upheld = Boolean.TRUE.equals(request.getUpheld());
        // 驳回举报却执行处置动作属于前后矛盾，直接拦下避免"驳回但商品已下架"这类脏数据
        if (!upheld && action != ReportHandleAction.NONE) {
            throw new BusinessException("驳回举报时不能执行处置动作");
        }
        if (upheld) {
            applyAction(report, action);
        }

        String handleResult = StringUtils.hasText(request.getHandleResult())
                ? request.getHandleResult().trim()
                : (upheld ? action.getDefaultResult() : "举报不成立，已驳回");

        // 条件更新：两个管理员同时处理同一条举报时只有一个能落库，
        // 后到的那个抛异常回滚，连带撤销它已执行的处置动作
        int rows = this.baseMapper.update(null, new LambdaUpdateWrapper<Report>()
                .eq(Report::getId, reportId)
                .eq(Report::getStatus, status.name())
                .set(Report::getStatus,
                        (upheld ? ReportStatus.RESOLVED : ReportStatus.REJECTED).name())
                .set(Report::getHandlerId, handlerId)
                .set(Report::getHandledAt, LocalDateTime.now())
                .set(Report::getHandleResult, handleResult));
        if (rows == 0) {
            throw new BusinessException("举报状态已变更，请刷新后重试");
        }
    }

    // ==================== 处置动作 ====================

    private void applyAction(Report report, ReportHandleAction action) {
        switch (action) {
            case NONE -> {
                // 只把举报标记为成立，适合"提醒卖家自行整改"等轻处置
            }
            case OFF_SHELF_PRODUCT -> offShelfReportedProduct(report);
            case DISABLE_USER -> disableReportedUser(report);
            case CANCEL_TRADE -> tradeService.cancelByAdmin(
                    requireTarget(report.getTradeId(), "该举报没有关联交易，无法关闭交易"),
                    "举报「" + report.getReason() + "」经管理员核实成立");
            case MARK_RATING_VIOLATION -> markRatingViolation(report);
        }
    }

    /**
     * 下架被举报商品。待审核商品走审核不通过，避免"审核队列里还躺着一件违规商品"。
     * 已被预约的商品不能直接下架，否则预约中的买家会失去商品。
     */
    private void offShelfReportedProduct(Report report) {
        Long productId = requireTarget(report.getProductId(), "该举报没有关联商品，无法下架商品");
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BusinessException("被举报的商品已被卖家删除");
        }

        String current = product.getStatus();
        String target;
        if (ProductStatus.ON_SALE.name().equals(current)) {
            target = ProductStatus.OFF_SHELF.name();
        } else if (ProductStatus.PENDING.name().equals(current)) {
            target = ProductStatus.REJECTED.name();
        } else if (ProductStatus.RESERVED.name().equals(current)) {
            throw new BusinessException("该商品已被预约，请先关闭相关交易再下架");
        } else {
            throw new BusinessException("该商品当前状态为「" + current + "」，无需下架，可改用其他处置方式");
        }

        int rows = productMapper.update(null, new LambdaUpdateWrapper<Product>()
                .eq(Product::getId, productId)
                .eq(Product::getStatus, current)
                .set(Product::getStatus, target)
                .set(ProductStatus.REJECTED.name().equals(target),
                        Product::getRejectReason, "商品被举报且核实违规，审核不通过"));
        if (rows == 0) {
            throw new BusinessException("商品状态已变更，请刷新后重试");
        }
    }

    private void disableReportedUser(Report report) {
        Long targetUserId = resolveReportedUserId(report);
        User target = targetUserId == null ? null : userMapper.selectById(targetUserId);
        if (target == null) {
            throw new BusinessException("被举报的用户不存在");
        }
        // 管理员账号只能由运维在数据库层面处置，避免后台互相禁用导致无人可管
        if (ROLE_ADMIN.equals(target.getRole())) {
            throw new BusinessException("不能通过举报处置禁用管理员账号");
        }
        if (target.getId().equals(report.getReporterId())) {
            throw new BusinessException("举报人与被举报人为同一账号，无法执行该处置");
        }
        if (!Integer.valueOf(1).equals(target.getStatus())) {
            throw new BusinessException("该账号已是禁用状态，无需重复处理");
        }

        int rows = userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, target.getId())
                .eq(User::getStatus, 1)
                .set(User::getStatus, 0));
        if (rows == 0) {
            throw new BusinessException("账号状态已变更，请刷新后重试");
        }
    }

    private void markRatingViolation(Report report) {
        Long ratingId = requireTarget(report.getRatingId(), "该举报没有关联评价，无法标记违规");
        SellerRating rating = sellerRatingMapper.selectById(ratingId);
        if (rating == null) {
            throw new BusinessException("被举报的评价已不存在");
        }
        if (!Integer.valueOf(1).equals(rating.getStatus())) {
            throw new BusinessException("该评价已被标记为违规，无需重复处理");
        }

        int rows = sellerRatingMapper.update(null, new LambdaUpdateWrapper<SellerRating>()
                .eq(SellerRating::getId, ratingId)
                .eq(SellerRating::getStatus, 1)
                .set(SellerRating::getStatus, 0));
        if (rows == 0) {
            throw new BusinessException("评价状态已变更，请刷新后重试");
        }
    }

    /**
     * 推导被举报人。
     * 商品举报 → 商品卖家；评价举报 → 评价作者（raterRole 区分方向）；
     * 交易举报 → 举报人的对手方（举报人是买家则目标是卖家，反之亦然）。
     */
    private Long resolveReportedUserId(Report report) {
        ReportType type = parseType(report.getReportType());
        switch (type) {
            case PRODUCT -> {
                Product product = report.getProductId() == null ? null
                        : productMapper.selectById(report.getProductId());
                if (product == null) {
                    throw new BusinessException("被举报的商品已被卖家删除，无法定位被举报人");
                }
                return product.getUserId();
            }
            case RATING -> {
                SellerRating rating = report.getRatingId() == null ? null
                        : sellerRatingMapper.selectById(report.getRatingId());
                if (rating == null) {
                    throw new BusinessException("被举报的评价已不存在，无法定位被举报人");
                }
                return RATER_ROLE_SELLER.equals(rating.getRaterRole())
                        ? rating.getSellerId() : rating.getBuyerId();
            }
            case TRADE -> {
                Trade trade = report.getTradeId() == null ? null
                        : tradeMapper.selectById(report.getTradeId());
                if (trade == null) {
                    throw new BusinessException("被举报的交易不存在，无法定位被举报人");
                }
                return trade.getBuyerId().equals(report.getReporterId())
                        ? trade.getSellerId() : trade.getBuyerId();
            }
            default -> throw new BusinessException("举报类型不合法");
        }
    }

    // ==================== 查询与转换 ====================

    private Report getExistingReport(Long reportId) {
        Report report = reportId == null ? null : this.getById(reportId);
        if (report == null) {
            throw new BusinessException("举报不存在");
        }
        return report;
    }

    /**
     * 批量转换：举报人 / 处理人昵称、商品标题、交易单号都带出来，
     * 管理员一眼就能判断该不该处理，不必再点进各个详情页。
     */
    private List<ReportVO> toReportVOs(List<Report> reports) {
        if (reports == null || reports.isEmpty()) {
            return List.of();
        }

        Set<Long> userIds = new HashSet<>();
        Set<Long> productIds = new HashSet<>();
        Set<Long> tradeIds = new HashSet<>();
        Set<Long> ratingIds = new HashSet<>();
        for (Report report : reports) {
            if (report.getReporterId() != null) {
                userIds.add(report.getReporterId());
            }
            if (report.getHandlerId() != null) {
                userIds.add(report.getHandlerId());
            }
            if (report.getProductId() != null) {
                productIds.add(report.getProductId());
            }
            if (report.getTradeId() != null) {
                tradeIds.add(report.getTradeId());
            }
            if (report.getRatingId() != null) {
                ratingIds.add(report.getRatingId());
            }
        }

        Map<Long, User> users = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                        .collect(Collectors.toMap(User::getId, Function.identity()));
        Map<Long, Product> products = productIds.isEmpty() ? Map.of()
                : productMapper.selectBatchIds(productIds).stream()
                        .collect(Collectors.toMap(Product::getId, Function.identity()));
        Map<Long, Trade> trades = tradeIds.isEmpty() ? Map.of()
                : tradeMapper.selectBatchIds(tradeIds).stream()
                        .collect(Collectors.toMap(Trade::getId, Function.identity()));
        Map<Long, SellerRating> ratings = ratingIds.isEmpty() ? Map.of()
                : sellerRatingMapper.selectBatchIds(ratingIds).stream()
                        .collect(Collectors.toMap(SellerRating::getId, Function.identity()));

        // 先按类型反推"被举报人"：举报表只记被举报**对象**，不记被举报**人**。
        //   商品举报 → 商品的卖家
        //   评价举报 → 被评价人（rateeId）
        //   交易举报 → 举报人的对手方
        Map<Long, Long> targetByReportId = new HashMap<>();
        for (Report report : reports) {
            Long target = null;
            if (ReportType.PRODUCT.name().equals(report.getReportType())) {
                Product p = report.getProductId() == null ? null : products.get(report.getProductId());
                target = p == null ? null : p.getUserId();
            } else if (ReportType.RATING.name().equals(report.getReportType())) {
                SellerRating r = report.getRatingId() == null ? null : ratings.get(report.getRatingId());
                if (r != null) {
                    // 评价人是谁，被评价人就是另一方
                    target = "BUYER".equalsIgnoreCase(r.getRaterRole()) ? r.getSellerId() : r.getBuyerId();
                }
            } else if (ReportType.TRADE.name().equals(report.getReportType())) {
                Trade t = report.getTradeId() == null ? null : trades.get(report.getTradeId());
                if (t != null && report.getReporterId() != null) {
                    target = report.getReporterId().equals(t.getBuyerId()) ? t.getSellerId() : t.getBuyerId();
                }
            }
            if (target != null) {
                targetByReportId.put(report.getId(), target);
                userIds.add(target);
            }
        }

        // 把被举报人补进昵称映射（上面构造 users 时还不知道会有这些 ID）
        Set<Long> missing = targetByReportId.values().stream()
                .filter(id -> !users.containsKey(id))
                .collect(Collectors.toSet());
        if (!missing.isEmpty()) {
            Map<Long, User> extra = userMapper.selectBatchIds(missing).stream()
                    .collect(Collectors.toMap(User::getId, Function.identity()));
            extra.forEach(users::putIfAbsent);
        }

        // 统计每个被举报人的历史被举报次数：单次举报证明不了什么，
        // "同一个人反复被举报"才是管理员可用的模式证据。
        Map<Long, Long> reportedCounts = new HashMap<>();
        for (Long targetId : new HashSet<>(targetByReportId.values())) {
            reportedCounts.put(targetId, countReportsAgainstUser(targetId));
        }

        return reports.stream().map(report -> {
            ReportVO vo = new ReportVO();
            vo.setId(report.getId());
            vo.setReportType(report.getReportType());
            vo.setStatus(report.getStatus());
            vo.setReason(report.getReason());
            vo.setDescription(report.getDescription());
            vo.setReporterId(report.getReporterId());
            vo.setProductId(report.getProductId());
            vo.setTradeId(report.getTradeId());
            vo.setRatingId(report.getRatingId());
            vo.setHandlerId(report.getHandlerId());
            vo.setHandleResult(report.getHandleResult());
            vo.setHandledAt(report.getHandledAt());
            vo.setCreatedAt(report.getCreatedAt());

            User reporter = users.get(report.getReporterId());
            vo.setReporterNickname(reporter != null ? reporter.getNickname() : null);
            if (report.getHandlerId() != null) {
                User handler = users.get(report.getHandlerId());
                vo.setHandlerNickname(handler != null ? handler.getNickname() : null);
            }

            Product product = report.getProductId() == null ? null : products.get(report.getProductId());
            vo.setProductTitle(product != null ? product.getTitle() : null);
            Trade trade = report.getTradeId() == null ? null : trades.get(report.getTradeId());
            vo.setTradeNo(trade != null ? trade.getTradeNo() : null);

            Long targetId = targetByReportId.get(report.getId());
            if (targetId != null) {
                User target = users.get(targetId);
                vo.setTargetUserId(targetId);
                vo.setTargetNickname(target != null ? target.getNickname() : null);
                vo.setTargetReportedCount(reportedCounts.getOrDefault(targetId, 0L));
            }
            return vo;
        }).toList();
    }

    /**
     * 统计某个用户在本平台累计被举报的次数。
     *
     * 举报表只存被举报**对象**（商品/交易/评价），不存被举报**人**，
     * 所以没有一条 SQL 能直接数出来。这里的做法是按类型先查出该用户
     * 相关的对象 ID，再用 (report_type, 对象ID) 复合条件计数——
     * 全部走 IN 条件，不需要 JOIN，避免手拼 SQL。
     */
    private long countReportsAgainstUser(Long userId) {
        if (userId == null) {
            return 0L;
        }
        long total = 0L;

        // 商品举报：商品的卖家是 target
        List<Long> productIds = productMapper.selectObjs(new LambdaQueryWrapper<Product>()
                        .select(Product::getId)
                        .eq(Product::getUserId, userId))
                .stream().map(o -> ((Number) o).longValue()).toList();
        if (!productIds.isEmpty()) {
            total += baseMapper.selectCount(new LambdaQueryWrapper<Report>()
                    .eq(Report::getReportType, ReportType.PRODUCT.name())
                    .in(Report::getProductId, productIds));
        }

        // 评价举报：被评价人是"评价人"的对手方（评价表用 raterRole 区分评价方向）
        List<Long> ratingIds = sellerRatingMapper.selectObjs(new LambdaQueryWrapper<SellerRating>()
                        .select(SellerRating::getId)
                        .and(w -> w
                                .and(i -> i.eq(SellerRating::getRaterRole, "BUYER")
                                        .eq(SellerRating::getSellerId, userId))
                                .or(i -> i.eq(SellerRating::getRaterRole, "SELLER")
                                        .eq(SellerRating::getBuyerId, userId))))
                .stream().map(o -> ((Number) o).longValue()).toList();
        if (!ratingIds.isEmpty()) {
            total += baseMapper.selectCount(new LambdaQueryWrapper<Report>()
                    .eq(Report::getReportType, ReportType.RATING.name())
                    .in(Report::getRatingId, ratingIds));
        }

        // 交易举报：举报人的对手方是 target
        List<Long> tradeIds = tradeMapper.selectObjs(new LambdaQueryWrapper<Trade>()
                        .select(Trade::getId)
                        .and(w -> w.eq(Trade::getSellerId, userId).or().eq(Trade::getBuyerId, userId)))
                .stream().map(o -> ((Number) o).longValue()).toList();
        if (!tradeIds.isEmpty()) {
            total += baseMapper.selectCount(new LambdaQueryWrapper<Report>()
                    .eq(Report::getReportType, ReportType.TRADE.name())
                    .in(Report::getTradeId, tradeIds));
        }

        return total;
    }

    private ReportHandleAction parseAction(String value) {
        if (!StringUtils.hasText(value)) {
            return ReportHandleAction.NONE;
        }
        ReportHandleAction action = ReportHandleAction.of(value);
        if (action == null) {
            throw new BusinessException("处置动作不合法");
        }
        return action;
    }

    private ReportStatus parseStatus(String value) {
        for (ReportStatus status : ReportStatus.values()) {
            if (status.name().equals(value)) {
                return status;
            }
        }
        return null;
    }

    private ReportType parseType(String value) {
        for (ReportType type : ReportType.values()) {
            if (type.name().equalsIgnoreCase(value)) {
                return type;
            }
        }
        throw new BusinessException("举报类型不合法");
    }

    private Long requireTarget(Long targetId, String message) {
        if (targetId == null) {
            throw new BusinessException(message);
        }
        return targetId;
    }
}
