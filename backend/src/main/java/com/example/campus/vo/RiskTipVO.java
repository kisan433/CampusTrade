package com.example.campus.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 一条交易风险提示（SRS 21.5 / 计划书 8.6）。
 *
 * source 区分这条提示是"后端规则算出来的"还是"AI 分析出来的"：
 * 规则部分可复现、可解释，AI 部分只覆盖话术这类非结构化信号，
 * 前端把两者分别标注，避免把模型判断包装成平台结论。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RiskTipVO {

    /** HIGH / MEDIUM / INFO，仅用于展示排序与配色，不代表平台对交易的定性 */
    private String level;

    private String title;

    private String detail;

    /** RULE=后端规则，AI=模型分析 */
    private String source;

    public static RiskTipVO rule(String level, String title, String detail) {
        return new RiskTipVO(level, title, detail, "RULE");
    }

    public static RiskTipVO ai(String level, String title, String detail) {
        return new RiskTipVO(level, title, detail, "AI");
    }
}
