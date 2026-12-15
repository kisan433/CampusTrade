package com.example.campus.enums;

/**
 * 管理员处理举报时可执行的处置动作（见 ReportHandleRequest.action）。
 * 动作必须与举报类型匹配，由 ReportServiceImpl 校验：
 *   OFF_SHELF_PRODUCT      → 需要 productId
 *   CANCEL_TRADE           → 需要 tradeId
 *   MARK_RATING_VIOLATION  → 需要 ratingId
 *   DISABLE_USER           → 按举报类型推导被举报人（商品卖家 / 交易对手方 / 评价作者）
 *   NONE                   → 仅记录举报成立，不额外处置
 */
public enum ReportHandleAction {

    /** 不额外处置，只把举报标记为成立 */
    NONE("举报成立，仅作记录"),
    /** 下架被举报商品（待审核商品则直接审核不通过） */
    OFF_SHELF_PRODUCT("被举报商品已下架"),
    /** 禁用被举报用户账号 */
    DISABLE_USER("被举报账号已被禁用"),
    /** 管理员强制关闭被举报交易 */
    CANCEL_TRADE("被举报交易已被关闭"),
    /** 把被举报评价标记为违规，不再计入信用聚合 */
    MARK_RATING_VIOLATION("被举报评价已标记为违规");

    private final String defaultResult;

    ReportHandleAction(String defaultResult) {
        this.defaultResult = defaultResult;
    }

    /** 管理员未填写处理说明时使用的默认结论，保证处理留痕不为空 */
    public String getDefaultResult() {
        return defaultResult;
    }

    /** 大小写不敏感解析，未知取值返回 null 由调用方转成业务异常 */
    public static ReportHandleAction of(String value) {
        for (ReportHandleAction action : values()) {
            if (action.name().equalsIgnoreCase(value)) {
                return action;
            }
        }
        return null;
    }
}
