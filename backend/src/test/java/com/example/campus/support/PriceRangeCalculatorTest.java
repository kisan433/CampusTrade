package com.example.campus.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 价格参考的平台统计口径（SRS 21.4 方案 C）。
 * 这里的数字会直接展示给买卖双方，口径必须可复现，所以单独测。
 */
class PriceRangeCalculatorTest {

    private final PriceRangeCalculator calculator = new PriceRangeCalculator();

    private BigDecimal price(String value) {
        return new BigDecimal(value);
    }

    @Test
    @DisplayName("没有任何样本时不给区间")
    void returnsEmptyRangeWhenNoSample() {
        PriceRangeCalculator.Range range = calculator.compute(List.of());

        assertThat(range.empty()).isTrue();
        assertThat(range.sampleSize()).isZero();
        assertThat(range.min()).isNull();
        assertThat(range.max()).isNull();
        assertThat(range.median()).isNull();
    }

    @Test
    @DisplayName("样本不足 4 个时用最低到最高价，并标记为非四分位口径")
    void usesExtremesWhenSampleIsSmall() {
        PriceRangeCalculator.Range range =
                calculator.compute(List.of(price("180"), price("199"), price("300")));

        assertThat(range.sampleSize()).isEqualTo(3);
        assertThat(range.quartileBased()).isFalse();
        assertThat(range.min()).isEqualByComparingTo("180");
        assertThat(range.max()).isEqualByComparingTo("300");
        assertThat(range.median()).isEqualByComparingTo("199");
    }

    @Test
    @DisplayName("样本达到 4 个及以上时取四分位区间")
    void usesQuartileRangeWhenSampleIsEnough() {
        PriceRangeCalculator.Range range = calculator.compute(List.of(
                price("100"), price("200"), price("300"), price("400"), price("500")));

        assertThat(range.quartileBased()).isTrue();
        assertThat(range.sampleSize()).isEqualTo(5);
        assertThat(range.removedCount()).isZero();
        assertThat(range.min()).isEqualByComparingTo("200");
        assertThat(range.median()).isEqualByComparingTo("300");
        assertThat(range.max()).isEqualByComparingTo("400");
    }

    @Test
    @DisplayName("明显离谱的离群价会被剔除，并记录剔除个数")
    void removesOutlierPrice() {
        PriceRangeCalculator.Range range = calculator.compute(List.of(
                price("100"), price("110"), price("120"), price("130"), price("99999.99")));

        assertThat(range.removedCount()).isEqualTo(1);
        assertThat(range.sampleSize()).isEqualTo(4);
        assertThat(range.max()).isLessThan(price("99999.99"));
    }

    @Test
    @DisplayName("空值与非正价格不参与统计")
    void ignoresInvalidPrices() {
        PriceRangeCalculator.Range range = calculator.compute(
                Arrays.asList(price("100"), null, price("0"), price("-5"), price("200")));

        assertThat(range.sampleSize()).isEqualTo(2);
        assertThat(range.min()).isEqualByComparingTo("100");
        assertThat(range.max()).isEqualByComparingTo("200");
    }
}
