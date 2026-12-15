package com.example.campus.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.campus.common.PageResult;
import com.example.campus.entity.Trade;
import com.example.campus.entity.TradeFee;
import com.example.campus.vo.TradeFeeVO;

import java.math.BigDecimal;

/** 平台服务费台账：按成交额计费 */
public interface TradeFeeService extends IService<TradeFee> {

    /**
     * 交易完成时生成台账；同一交易只会有一条（uk_trade 兜底）。
     * payChannel 记录交易实际采用的渠道，用于台账留痕。
     */
    TradeFee generateForTrade(Trade trade, BigDecimal confirmedAmount, String payChannel);

    /** 预估服务费，用于卖家在接受方案前知情 */
    BigDecimal estimate(BigDecimal baseAmount);

    /** 计费规则说明文案 */
    String ruleText();

    /** 管理端台账列表 */
    PageResult<TradeFeeVO> pageForAdmin(String status, long current, long size);

    /** 管理端标记已结算 */
    void settle(Long feeId);

    /** 已结算服务费合计 */
    BigDecimal settledTotal();

    /** 待结算服务费合计 */
    BigDecimal pendingTotal();
}
