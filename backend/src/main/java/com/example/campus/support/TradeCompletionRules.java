package com.example.campus.support;

import java.util.function.BooleanSupplier;

/**
 * 交易完成的判定规则（计划书 6.3：双确认 + 钱货两清）。
 *
 * 抽成纯函数后，判定条件可以脱离数据库与 Spring 容器被测试覆盖。
 *
 * 三个条件缺一不可，顺序即短路顺序：
 *   1. 买卖双方都已确认；
 *   2. **交割已验证**——必须存在一条买家当面核销的交割码记录，
 *      这是"交割真的发生过"的唯一客观依据；
 *   3. 已确认到位的款项覆盖成交价。
 */
public final class TradeCompletionRules {

    private TradeCompletionRules() {
    }

    /** 买卖双方是否都确认过（1=已确认） */
    public static boolean bothConfirmed(Integer buyerConfirmed, Integer sellerConfirmed) {
        return Integer.valueOf(1).equals(buyerConfirmed) && Integer.valueOf(1).equals(sellerConfirmed);
    }

    /**
     * 是否满足"交易完成"的判定。
     *
     * 条件 2 是新增的硬门槛：在此之前完成判定只看"双方声明 + 款项"，
     * 而声明区分不出真假——卖家可以谎称已交付、买家可以谎称未收到，
     * 双方陈述对称导致管理员无从裁定。要求存在买家当面核销的交割记录后，
     * 卖家无法凭空产生核销记录，撒谎成本被抬到"必须让买家到场"。
     *
     * 款项是否满足仍用 Supplier 传入而不是布尔值：原来的实现是"先看双确认，再查支付"，
     * 传入布尔值会让查询被提前执行，双确认未达成时白查一次支付汇总。
     * 用 Supplier 既保留短路，又能让测试断言"未双确认时不去查支付"。
     */
    public static boolean canComplete(Integer buyerConfirmed, Integer sellerConfirmed,
                                      boolean deliveryVerified,
                                      BooleanSupplier paymentSatisfied) {
        return bothConfirmed(buyerConfirmed, sellerConfirmed)
                && deliveryVerified
                && paymentSatisfied.getAsBoolean();
    }
}
