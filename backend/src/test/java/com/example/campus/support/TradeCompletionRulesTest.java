package com.example.campus.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 交易完成判定（计划书 6.3）：必须"双方确认 + 交割已验证 + 款项满足"三者同时成立。
 *
 * 其中"交割已验证"是本次新增的硬门槛：在此之前完成判定只看双方声明与款项，
 * 而声明区分不出真假——卖家可以谎称已交付、买家可以谎称未收到。抽成纯函数后
 * 三个条件与短路顺序都能直接覆盖，不需要数据库。
 */
class TradeCompletionRulesTest {

    @Test
    @DisplayName("双方都确认、交割已核销且款项满足时才可完成")
    void completesWhenBothConfirmedAndDeliveredAndPaid() {
        assertThat(TradeCompletionRules.canComplete(1, 1, true, () -> true)).isTrue();
    }

    @Test
    @DisplayName("只有一方确认时不可完成")
    void requiresBothConfirmations() {
        assertThat(TradeCompletionRules.canComplete(1, 0, true, () -> true)).isFalse();
        assertThat(TradeCompletionRules.canComplete(0, 1, true, () -> true)).isFalse();
        assertThat(TradeCompletionRules.canComplete(null, null, true, () -> true)).isFalse();
    }

    @Test
    @DisplayName("双方确认但款项未满足时不可完成（交易停在 MEETING）")
    void staysMeetingWhenPaymentNotSatisfied() {
        assertThat(TradeCompletionRules.canComplete(1, 1, true, () -> false)).isFalse();
    }

    @Test
    @DisplayName("没有当面核销的交割记录时不可完成，即使双方都确认且款项满足")
    void requiresVerifiedHandover() {
        // 卖家谎称已交付、买家已付款的场景：缺的就是第二条
        assertThat(TradeCompletionRules.canComplete(1, 1, false, () -> true)).isFalse();
    }

    @Test
    @DisplayName("未双确认时不去查询支付汇总（保留短路，避免多余查询）")
    void doesNotQueryPaymentWhenNotBothConfirmed() {
        AtomicBoolean queried = new AtomicBoolean(false);

        boolean result = TradeCompletionRules.canComplete(1, 0, true, () -> {
            queried.set(true);
            return true;
        });

        assertThat(result).isFalse();
        assertThat(queried).isFalse();
    }

    @Test
    @DisplayName("交割未核销时也不去查询支付汇总（新增条件同样保留短路）")
    void doesNotQueryPaymentWhenHandoverNotVerified() {
        AtomicBoolean queried = new AtomicBoolean(false);

        boolean result = TradeCompletionRules.canComplete(1, 1, false, () -> {
            queried.set(true);
            return true;
        });

        assertThat(result).isFalse();
        assertThat(queried).isFalse();
    }
}
