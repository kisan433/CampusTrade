package com.example.campus.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.campus.common.PageResult;
import com.example.campus.dto.AdminTradeQueryRequest;
import com.example.campus.dto.ProposalCreateRequest;
import com.example.campus.dto.TradeCreateRequest;
import com.example.campus.dto.TradeMessageRequest;
import com.example.campus.entity.Trade;
import com.example.campus.vo.AdminTradeVO;
import com.example.campus.vo.TradeDetailVO;
import com.example.campus.vo.TradeListVO;
import com.example.campus.vo.TradeUrgencyVO;

public interface TradeService extends IService<Trade> {

    /** 发起交易，同时提交第一个方案（SRS 11.2） */
    Long createTrade(Long buyerId, TradeCreateRequest request);

    /**
     * 我参与的交易。role 传 BUYER / SELLER 可只看一侧，传 null 看全部。
     * 查询条件里的用户ID由服务端强制，不接受调用方指定。
     */
    PageResult<TradeListVO> pageMyTrades(Long userId, String role, String status, long current, long size);

    /** 交易详情，含完整协商历史、消息、预约与评价。只有买卖双方可访问 */
    TradeDetailVO getDetail(Long userId, Long tradeId);

    /** 提出新一轮方案，此前的 PROPOSED 方案转为 SUPERSEDED，历史保留 */
    Long createProposal(Long userId, Long tradeId, ProposalCreateRequest request);

    /** 接受对方方案：生成预约、快照成交价、商品转为 RESERVED */
    void acceptProposal(Long userId, Long tradeId, Long proposalId);

    /** 拒绝方案。卖家拒绝首个意向会直接关闭交易 */
    void rejectProposal(Long userId, Long tradeId, Long proposalId);

    /** 发送沟通消息，不改变交易状态 */
    Long sendMessage(Long userId, Long tradeId, TradeMessageRequest request);

    /** 任一方取消交易，已预约的商品释放回在售 */
    void cancelTrade(Long userId, Long tradeId);

    /** 买家确认收到。单方确认不会让交易完成 */
    void confirmByBuyer(Long userId, Long tradeId);

    /** 卖家确认交付。单方确认不会让交易完成 */
    void confirmBySeller(Long userId, Long tradeId);

    /** 管理端交易列表，可按状态与交易号筛选 */
    PageResult<AdminTradeVO> pageForAdmin(AdminTradeQueryRequest query);

    /**
     * 管理员强制关闭交易（SRS 24 交易管理 / 举报处置）。
     * 与用户主动取消共用同一套副作用：释放商品、作废预约与待决方案、写入系统留言。
     */
    void cancelByAdmin(Long tradeId, String reason);

    /**
     * 加急提醒对方（计划书 4.3：平台没有 WebSocket，短轮询之外还需要一条主动提醒通道）。
     * 按其登记手机号模拟发送短信；对方未绑定手机号时降级为站内提醒。
     * 同一交易同一方在冷却期内只能成功加急一次，避免刷屏。
     */
    TradeUrgencyVO urgeTrade(Long userId, Long tradeId);
}
