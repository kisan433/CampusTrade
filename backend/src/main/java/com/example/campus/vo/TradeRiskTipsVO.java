package com.example.campus.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 交易风险提示结果。
 *
 * {@code aiUsed=false} 表示这次只给了规则提示（AI 未配置或调用失败），
 * 前端据此提示"AI 分析暂不可用"，而不是把整页判为失败——
 * 风险提示本身不依赖 AI 也能用（SRS 阶段 13：AI 挂掉不能影响正常流程）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TradeRiskTipsVO {

    private boolean aiUsed;

    private List<RiskTipVO> tips;
}
