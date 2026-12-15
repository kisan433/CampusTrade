package com.example.campus.service;

/**
 * 用户履约与争议统计（识别惯犯）。
 *
 * 动因：单笔争议往往证不出谁在撒谎——"卖家谎称已交付"与"买家谎称未收到"
 * 在数据上是对称的。但**同一个人反复出现在同类争议里**是可用的模式证据，
 * 而原系统只记录单笔交易，管理员要看历史得自己去翻。
 *
 * 因此把裁定结论回写为累计计数，并在争议证据包、举报处理页、交易详情页展示，
 * 让"历史"成为可被看见的信号。真实平台的威慑从来不是"平台记了我一笔"，
 * 而是"我的记录对方能看到"。
 */
public interface UserStatsService {

    /**
     * 记录一次争议裁定：双方参与次数各 +1，被认定不利的一方可选败诉 +1。
     *
     * @param buyerId  买家用户ID
     * @param sellerId 卖家用户ID
     * @param loserId  被裁定不利的一方；双方都无法认定时传 null（只累计参与次数）
     */
    void recordDisputeResolved(Long buyerId, Long sellerId, Long loserId);

    /**
     * 记录一次履约统计：交割未完成（被裁定为未交付/未到场）。
     * 与 {@link #recordDisputeResolved} 分开，因为"未履约"与"争议败诉"是两个维度：
     * 一方可能确实未履约但争议只因金额分歧而部分退款成立。
     */
    void recordNoShow(Long userId);
}
