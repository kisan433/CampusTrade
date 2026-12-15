package com.example.campus.vo;

import lombok.Data;

/**
 * 一条推荐的交易时间与地点（SRS 21.3）。
 *
 * 只是候选：用户点「采用」后仍然走正常的提方案接口，由后端重新校验时间与地点（SRS 21.6）。
 */
@Data
public class ScheduleSuggestionVO {

    /** yyyy-MM-dd */
    private String tradeDate;

    /** HH:mm */
    private String tradeTimeStart;

    /** 平台启用中的校园交易点 ID */
    private Long locationId;

    /** 展示用名称，例如「主校区 · 图书馆一楼（教学区）」 */
    private String locationName;

    /** 推荐理由，便于双方判断 */
    private String reason;
}
