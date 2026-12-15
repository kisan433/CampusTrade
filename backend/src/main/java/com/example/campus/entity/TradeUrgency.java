package com.example.campus.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 交易加急提醒。
 *
 * 平台是短轮询而非 WebSocket，等待对方响应的一方可能长时间看不到新方案，
 * 因此提供「加急」：按其登记的手机号发送一次短信提醒（本项目不接真实网关，
 * 仅模拟下发并留痕，对方未绑定手机号时降级为站内提醒）。
 * 单独建表而不是只写一条留言，是因为冷却判断与加急次数统计需要按人按时间查询。
 */
@Data
@TableName("trade_urgency")
public class TradeUrgency {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tradeId;

    /** 发起加急的用户ID */
    private Long userId;

    /** 发起人角色：BUYER / SELLER */
    private String userRole;

    /** 被提醒的对方用户ID */
    private Long targetUserId;

    /** 是否发送了短信（模拟）：1=是，0=对方未绑定手机号 */
    private Integer smsSent;

    /** 是否写入了站内通知：恒为 1，站内通知不依赖手机号 */
    private Integer inAppSent;

    private String content;

    /** 下发状态：SENT / FAILED */
    private String status;

    private LocalDateTime createdAt;
}
