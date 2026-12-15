package com.example.campus.enums;

/** 管理员对退货争议的裁决结论 */
public enum DisputeConclusion {

    /** 判定退款成立：退款登记生效（金额可由管理员裁定） */
    REFUND_APPROVED,
    /** 判定退款不成立：担保款放行给卖家，退货协商终止 */
    REFUND_REJECTED,
    /** 证据不足：退回双方继续协商 */
    BACK_TO_NEGOTIATION;

    public static DisputeConclusion of(String value) {
        for (DisputeConclusion conclusion : values()) {
            if (conclusion.name().equalsIgnoreCase(value)) {
                return conclusion;
            }
        }
        return null;
    }
}
