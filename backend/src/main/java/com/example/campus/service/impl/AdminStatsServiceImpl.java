package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.campus.entity.Category;
import com.example.campus.entity.Product;
import com.example.campus.entity.Report;
import com.example.campus.entity.SellerRating;
import com.example.campus.entity.Trade;
import com.example.campus.entity.User;
import com.example.campus.enums.ProductStatus;
import com.example.campus.enums.ReportStatus;
import com.example.campus.enums.TradeStatus;
import com.example.campus.mapper.CategoryMapper;
import com.example.campus.mapper.ProductMapper;
import com.example.campus.mapper.ReportMapper;
import com.example.campus.mapper.SellerRatingMapper;
import com.example.campus.mapper.TradeMapper;
import com.example.campus.mapper.UserMapper;
import com.example.campus.service.AdminStatsService;
import com.example.campus.service.AdminDisputeService;
import com.example.campus.service.TradeFeeService;
import com.example.campus.vo.AdminStatsVO;
import com.example.campus.vo.CategoryProductStatVO;
import com.example.campus.vo.DailyCountStatVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminStatsServiceImpl implements AdminStatsService {

    /** 日序列（交易量 / 新增商品 / 新增用户）的时间窗口，图例与接口都按这个口径展示 */
    private static final int DAILY_WINDOW_DAYS = 14;

    private final UserMapper userMapper;
    private final ProductMapper productMapper;
    private final CategoryMapper categoryMapper;
    private final TradeMapper tradeMapper;
    private final ReportMapper reportMapper;
    private final SellerRatingMapper sellerRatingMapper;
    private final TradeFeeService tradeFeeService;
    private final AdminDisputeService adminDisputeService;

    @Override
    public AdminStatsVO getStats() {
        AdminStatsVO stats = new AdminStatsVO();

        stats.setUserCount(userMapper.selectCount(null));
        stats.setProductCount(productMapper.selectCount(null));
        stats.setCategoryCount(categoryMapper.selectCount(null));
        stats.setRatingCount(sellerRatingMapper.selectCount(null));

        stats.setOnSaleCount(productMapper.selectCount(new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, ProductStatus.ON_SALE.name())));
        stats.setPendingProductCount(productMapper.selectCount(new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, ProductStatus.PENDING.name())));

        stats.setCompletedTradeCount(tradeMapper.selectCount(new LambdaQueryWrapper<Trade>()
                .eq(Trade::getStatus, TradeStatus.COMPLETED.name())));

        // 进行中 = 所有非终态交易
        List<String> finalStatuses = finalStatusNames();
        stats.setOngoingTradeCount(tradeMapper.selectCount(new LambdaQueryWrapper<Trade>()
                .notIn(Trade::getStatus, finalStatuses)));

        stats.setFinishedTradeCount(tradeMapper.selectCount(new LambdaQueryWrapper<Trade>()
                .in(Trade::getStatus, finalStatuses)));
        stats.setSuccessRate(percent(stats.getCompletedTradeCount(), stats.getFinishedTradeCount()));

        stats.setPendingReportCount(reportMapper.selectCount(new LambdaQueryWrapper<Report>()
                .eq(Report::getStatus, ReportStatus.PENDING.name())));

        stats.setCategoryDistribution(categoryDistribution());
        stats.setDailyTradeCounts(dailyTradeCounts());
        stats.setDailyProductCounts(dailySeries(productMapper));
        stats.setDailyUserCounts(dailySeries(userMapper));

        // 平台服务费台账合计：已结算与待结算分开看，便于管理端对账
        stats.setSettledFeeAmount(tradeFeeService.settledTotal());
        stats.setPendingFeeAmount(tradeFeeService.pendingTotal());
        stats.setPendingDisputeCount(adminDisputeService.countPending());

        return stats;
    }

    // ==================== 图表数据（计划书阶段 12） ====================

    /**
     * 分类商品占比。
     * 用 GROUP BY 让数据库做聚合，而不是把商品全查出来在内存里分组——
     * 数据量涨上去以后两者的差距会非常明显。
     * select 里的 SQL 片段是硬编码常量、不含任何用户输入（计划书 17.1）。
     */
    private List<CategoryProductStatVO> categoryDistribution() {
        QueryWrapper<Product> wrapper = new QueryWrapper<>();
        wrapper.select("category_id AS categoryId", "COUNT(*) AS productCount")
                .groupBy("category_id");
        List<Map<String, Object>> rows = productMapper.selectMaps(wrapper);
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }

        Map<Long, Long> counts = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            counts.put(longAt(row, "categoryId"), longAt(row, "productCount"));
        }

        Map<Long, String> names = counts.isEmpty() ? Map.of()
                : categoryMapper.selectBatchIds(counts.keySet()).stream()
                        .collect(Collectors.toMap(Category::getId, Category::getName, (a, b) -> a));

        return counts.entrySet().stream()
                .map(entry -> new CategoryProductStatVO(
                        entry.getKey(),
                        names.getOrDefault(entry.getKey(), "已删除分类"),
                        entry.getValue()))
                .sorted(Comparator.comparingLong(CategoryProductStatVO::getProductCount).reversed())
                .toList();
    }

    /** 近 14 天每日新增交易量 */
    private List<DailyCountStatVO> dailyTradeCounts() {
        return dailySeries(tradeMapper);
    }

    /**
     * 近 14 天每日计数序列，交易量 / 新增商品 / 新增用户三张折线图共用。
     * 数据库只返回"有数据的日期"，缺口在这里补 0，保证前端拿到连续序列。
     */
    private <T> List<DailyCountStatVO> dailySeries(BaseMapper<T> mapper) {
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(DAILY_WINDOW_DAYS - 1L);

        QueryWrapper<T> wrapper = new QueryWrapper<>();
        wrapper.select("DATE(created_at) AS statDate", "COUNT(*) AS itemCount")
                .ge("created_at", from.atStartOfDay())
                .groupBy("DATE(created_at)");

        Map<String, Long> counts = new HashMap<>();
        List<Map<String, Object>> data = mapper.selectMaps(wrapper);
        if (data != null) {
            for (Map<String, Object> row : data) {
                counts.put(stringAt(row, "statDate"), longAt(row, "itemCount"));
            }
        }

        List<DailyCountStatVO> series = new ArrayList<>(DAILY_WINDOW_DAYS);
        for (int i = 0; i < DAILY_WINDOW_DAYS; i++) {
            String date = from.plusDays(i).toString();
            series.add(new DailyCountStatVO(date, counts.getOrDefault(date, 0L)));
        }
        return series;
    }

    private List<String> finalStatusNames() {
        return Arrays.stream(TradeStatus.values())
                .filter(TradeStatus::isFinal)
                .map(TradeStatus::name)
                .toList();
    }

    /** 百分比，保留 1 位小数；分母为 0 时返回 0.0 而不是抛除零异常 */
    private BigDecimal percent(Long numerator, Long denominator) {
        if (numerator == null || denominator == null || denominator <= 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(numerator)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 1, RoundingMode.HALF_UP);
    }

    /**
     * selectMaps 的键取自 JDBC 列标签，不同驱动的大小写不保证一致，
     * 因此这里做大小写不敏感查找，避免图表因为一个 key 大小写而全为 0。
     */
    private Long longAt(Map<String, Object> row, String key) {
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(key)) {
                Object value = entry.getValue();
                return value instanceof Number number ? number.longValue() : 0L;
            }
        }
        return 0L;
    }

    private String stringAt(Map<String, Object> row, String key) {
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(key)) {
                return entry.getValue() == null ? "" : String.valueOf(entry.getValue());
            }
        }
        return "";
    }
}
