package com.example.campus.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 每日计数序列中的一天（ECharts 折线图数据源）。
 *
 * 交易量、新增商品、新增用户三条曲线共用这一种结构，
 * 缺失的日期会在服务端补 0，前端拿到的一定是连续的日期序列，
 * 否则折线图会把"当天没有数据"的那天跳过，看起来像是数据丢了。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DailyCountStatVO {

    /** 形如 2026-09-15 */
    private String date;

    /** 当天的记录数（按 created_at 计算） */
    private Long count;
}
