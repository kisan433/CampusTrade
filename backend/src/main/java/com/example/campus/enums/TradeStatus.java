package com.example.campus.enums;

import java.util.Set;

/**
 * 交易状态机（计划书 11.2 / 11.3）
 *
 * 正常流转：PENDING_CONFIRM → NEGOTIATING → RESERVED → MEETING → COMPLETED
 * 异常流转：PENDING_CONFIRM → REJECTED
 *           NEGOTIATING / RESERVED / MEETING → CANCELLED
 *           RESERVED → EXPIRED
 *
 * 状态只能由后端根据业务规则推进，不接受前端直接指定。
 *
 * 完成条件（RESERVED/MEETING → COMPLETED）自本轮起多了一道硬门槛：
 * 除"双方确认 + 款项覆盖成交价"外，还要求**存在一条买家当面核销的交割记录**
 * （见 trade_handover 与 TradeCompletionRules）。这一步是为了让"确认"不再
 * 只是一句无法验证的声明——卖家谎称已交付时他产生不出买家的核销记录，
 * 买家谎称未收到时也无法解释自己为何核销过。超时自动确认同样受此门槛约束：
 * 没有核销记录时不再放款，而是按超时未完成释放商品，把钱留在担保里待裁定。
 */
public enum TradeStatus {

    /** 买家已发起，待卖家响应 */
    PENDING_CONFIRM,
    /** 双方多轮协商中 */
    NEGOTIATING,
    /** 方案已达成，已生成校园预约 */
    RESERVED,
    /** 已到约定时间，等待现场双确认 */
    MEETING,
    /** 买家确认收到 + 卖家确认交付，交易完成 */
    COMPLETED,
    /** 任一方取消 */
    CANCELLED,
    /** 超过 expire_at 未完成 */
    EXPIRED,
    /** 卖家拒绝买家的首次交易意向 */
    REJECTED;

    /** 终态：进入后不可再流转 */
    private static final Set<TradeStatus> FINAL = Set.of(COMPLETED, CANCELLED, EXPIRED, REJECTED);

    /** 允许取消交易的状态 */
    private static final Set<TradeStatus> CANCELLABLE = Set.of(PENDING_CONFIRM, NEGOTIATING, RESERVED, MEETING);

    /** 允许继续提方案协商的状态 */
    private static final Set<TradeStatus> NEGOTIABLE = Set.of(PENDING_CONFIRM, NEGOTIATING);

    public boolean isFinal() {
        return FINAL.contains(this);
    }

    public boolean isCancellable() {
        return CANCELLABLE.contains(this);
    }

    public boolean isNegotiable() {
        return NEGOTIABLE.contains(this);
    }

    public static TradeStatus of(String value) {
        for (TradeStatus status : values()) {
            if (status.name().equals(value)) {
                return status;
            }
        }
        return null;
    }
}
