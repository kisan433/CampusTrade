package com.example.campus.support;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 价格参考的平台统计口径（SRS 21.4 的方案 C 部分）。
 *
 * 从 AiAssistService 里单独抽出来，是因为这里的口径直接决定给用户看的金额，
 * 而且踩过一次坑（3 个样本时四分位会退化成中位数），需要能被单元测试覆盖。
 *
 * 口径：
 *   - 样本 ≥ {@link #MIN_SAMPLE_FOR_QUARTILE} 时先按 IQR 法剔除离群值，再取四分位区间；
 *   - 样本不足时直接给最低到最高价，并通过 {@code quartileBased=false} 让调用方如实说明"样本少"；
 *   - 任何情况下都不给出区间以外的推测。
 */
@Component
public class PriceRangeCalculator {

    /** 少于这个数量时不用四分位：3 个样本算出来的 Q1 会等于中位数，区间失真 */
    public static final int MIN_SAMPLE_FOR_QUARTILE = 4;

    /**
     * 计算结果。
     *
     * @param sampleSize    剔除离群值后参与统计的样本数
     * @param removedCount  被剔除的离群值个数
     * @param quartileBased true=区间取四分位范围，false=区间为极值范围（样本少）
     */
    public record Range(BigDecimal min,
                        BigDecimal max,
                        BigDecimal median,
                        int sampleSize,
                        int removedCount,
                        boolean quartileBased) {

        /** 没有任何样本时为 true，调用方据此提示"暂无法给出区间" */
        public boolean empty() {
            return sampleSize == 0;
        }
    }

    public Range compute(List<BigDecimal> prices) {
        if (prices == null || prices.isEmpty()) {
            return new Range(null, null, null, 0, 0, false);
        }

        List<BigDecimal> sorted = prices.stream()
                .filter(price -> price != null && price.signum() > 0)
                .sorted()
                .collect(ArrayList::new, ArrayList::add, ArrayList::addAll);
        if (sorted.isEmpty()) {
            return new Range(null, null, null, 0, 0, false);
        }

        List<BigDecimal> cleaned = removeOutliers(sorted);
        int removed = sorted.size() - cleaned.size();
        BigDecimal median = percentile(cleaned, 0.5);

        if (cleaned.size() < MIN_SAMPLE_FOR_QUARTILE) {
            return new Range(cleaned.get(0), cleaned.get(cleaned.size() - 1), median,
                    cleaned.size(), removed, false);
        }
        return new Range(percentile(cleaned, 0.25), percentile(cleaned, 0.75), median,
                cleaned.size(), removed, true);
    }

    /**
     * IQR 法剔除离群值：超出 [Q1 - 1.5·IQR, Q3 + 1.5·IQR] 的样本视为离群价。
     * 样本少于 4 个时不做处理——样本太少时四分位本身不稳定，剔除反而更容易误删。
     */
    List<BigDecimal> removeOutliers(List<BigDecimal> sorted) {
        if (sorted.size() < MIN_SAMPLE_FOR_QUARTILE) {
            return sorted;
        }
        BigDecimal q1 = percentile(sorted, 0.25);
        BigDecimal q3 = percentile(sorted, 0.75);
        BigDecimal iqr = q3.subtract(q1);
        BigDecimal lower = q1.subtract(iqr.multiply(new BigDecimal("1.5")));
        BigDecimal upper = q3.add(iqr.multiply(new BigDecimal("1.5")));
        List<BigDecimal> kept = sorted.stream()
                .filter(price -> price.compareTo(lower) >= 0 && price.compareTo(upper) <= 0)
                .collect(ArrayList::new, ArrayList::add, ArrayList::addAll);
        // 极端情况下全被判为离群（例如样本几乎全等），此时保留原样本，宁可范围宽也不能没有区间
        return kept.isEmpty() ? sorted : kept;
    }

    private BigDecimal percentile(List<BigDecimal> sorted, double ratio) {
        if (sorted.isEmpty()) {
            return null;
        }
        int index = (int) Math.round((sorted.size() - 1) * ratio);
        return sorted.get(Math.max(0, Math.min(sorted.size() - 1, index)))
                .setScale(2, RoundingMode.HALF_UP);
    }
}
