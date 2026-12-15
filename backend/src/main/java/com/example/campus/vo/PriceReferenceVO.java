package com.example.campus.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * AI 价格参考（SRS 21.4）。
 *
 * 两种口径同时返回，前端分区展示：
 *   - 平台口径（方案 C）：本平台同类商品的四分位区间与样本量，可复现、可解释；
 *   - 网页口径（方案 A）：多平台检索到的价格线索，取决于是否配置了搜索 API。
 *
 * 任何情况下都带 disclaimer，SRS 21.4 要求明确"仅供参考、不代表平台定价"。
 */
@Data
public class PriceReferenceVO {

    /** 平台口径的建议区间下限（样本不足时为 null） */
    private BigDecimal platformMin;

    /** 平台口径的建议区间上限 */
    private BigDecimal platformMax;

    /** 参与统计的样本数（**剔除离群值之后**，与区间、中位数同一口径） */
    private Long platformSampleSize;

    /** 命中的同类商品数（剔除离群值之前），前端展示"同类商品 N 件"用这个 */
    private Long platformMatchedCount;

    /** 被 IQR 法剔除的离群价个数 */
    private Integer platformRemovedOutliers;

    /**
     * 是否因该成色样本不足而放宽到了同类目全部商品。
     * true 时口径说明里不能再声称"按某成色统计"，否则与真实样本不符。
     */
    private Boolean platformConditionRelaxed;

    /** 口径说明，例如「数码产品 · 9成新：参与统计 4 件（已剔除 1 个离群价），区间取四分位范围」 */
    private String platformBasis;

    /** 平台口径的中位数，样本为 0 时 null */
    private BigDecimal platformMedian;

    /** 多平台检索到的价格线索；未启用或没搜到就是空数组 */
    private List<WebPriceItemVO> webItems;

    /** 本次是否真的用了网页检索（未配置搜索 Key 时为 false） */
    private boolean webSearchUsed;

    /** 网页检索不可用时的原因说明，便于前端如实提示 */
    private String webSearchHint;

    /** AI 生成的解释文案，失败时为 null（不影响数值展示） */
    private String summary;

    /** 固定免责声明 */
    private String disclaimer;
}
