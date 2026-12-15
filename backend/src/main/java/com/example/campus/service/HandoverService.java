package com.example.campus.service;

import com.example.campus.dto.HandoverRedeemRequest;
import com.example.campus.vo.HandoverCodeVO;
import com.example.campus.vo.HandoverVO;

/**
 * 当面交割验证（把"声明"变成"事件"）。
 *
 * 设计意图见 {@link com.example.campus.entity.TradeHandover} 的类注释。
 * 对外只暴露三个能力：出码、核销、查状态；码明文只在出码响应里出现一次。
 */
public interface HandoverService {

    /**
     * 卖家生成（或重新生成）交割码。
     * 重新生成时递增 codeVersion 并覆盖哈希，旧码立即失效。
     */
    HandoverCodeVO issueCode(Long userId, Long tradeId);

    /**
     * 买家当面核销交割码。核销成功即产生一条"交割已验证"的事实，
     * 交易完成判定据此放行。
     */
    HandoverVO redeem(Long userId, Long tradeId, HandoverRedeemRequest request);

    /** 查询交割状态，随交易详情返回；无记录时返回 null */
    HandoverVO detail(Long userId, Long tradeId);

    /**
     * 交割是否已验证——交易完成的**硬门槛**。
     * 没有已核销的交割记录时，即使双方都点了确认也不允许完成。
     */
    boolean hasVerifiedHandover(Long tradeId);
}
