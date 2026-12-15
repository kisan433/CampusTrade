package com.example.campus.service;

import com.example.campus.dto.ProposalCreateRequest;
import com.example.campus.entity.Trade;
import com.example.campus.vo.ReturnNegotiationVO;

/**
 * 退货协商（校内面交场景：不涉及物流寄回，退货同样走多轮协商 + 当面退还）。
 * 复用 trade_proposal 表，用 phase=RETURN 与购买协商区分。
 */
public interface ReturnRefundService {

    /** 任一方提出一轮退货方案（退款金额 + 当面退还时间地点） */
    Long createProposal(Long userId, Long tradeId, ProposalCreateRequest request);

    /** 接受对方退货方案：快照退款金额、状态转 AGREED */
    void acceptProposal(Long userId, Long tradeId, Long proposalId);

    /** 拒绝退货方案，协商继续或由对方再提 */
    void rejectProposal(Long userId, Long tradeId, Long proposalId);

    /** 当面退还双确认 */
    void confirmByBuyer(Long userId, Long tradeId);

    void confirmBySeller(Long userId, Long tradeId);

    /** 详情页用的退货协商汇总 */
    ReturnNegotiationVO summarize(Trade trade, Long currentUserId);

    /**
     * 惰性推进退货状态：
     * 约定时间到点 → MEETING；超过期限未双确认 → NEEDS_MANUAL（转管理员，不自动放款/扣款）。
     */
    void refreshReturnStatus(Trade trade);
}
