package com.example.campus.vo;

import lombok.Data;

import java.util.List;

/**
 * 管理端商品 AI 预审结果。
 *
 * 定位是"给审核员看的第二双眼睛"：只指出文案与图片里值得核实的点，
 * 不给通过 / 退回的最终结论——审核结论始终由管理员做出（SRS 21.6、24）。
 */
@Data
public class ProductReviewVO {

    /** HIGH / MEDIUM / LOW：整体需要核实的程度，仅作参考 */
    private String riskLevel;

    /** 一句话结论 */
    private String summary;

    /** 具体关注点，复用风险提示的结构（source 固定为 AI） */
    private List<RiskTipVO> points;
}
