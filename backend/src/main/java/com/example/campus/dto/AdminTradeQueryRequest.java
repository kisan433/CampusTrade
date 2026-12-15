package com.example.campus.dto;

import lombok.Data;

/** 管理端交易列表查询条件，由 GET 查询参数绑定 */
@Data
public class AdminTradeQueryRequest {

    /** 见 TradeStatus，不传看全部 */
    private String status;

    /** 关键词，匹配交易单号 */
    private String keyword;

    /** 退货协商状态筛选；传 NEEDS_MANUAL 可只看待管理员处理的超时争议 */
    private String refundStatus;

    private Long current = 1L;

    private Long size = 10L;
}
