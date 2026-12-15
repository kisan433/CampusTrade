package com.example.campus.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 加急提醒的结果，前端用它渲染「已提醒对方」的弹窗。
 * 短信是模拟下发的，因此把渠道与脱敏手机号一并返回，
 * 让用户明确知道是通过什么方式提醒的。
 */
@Data
public class TradeUrgencyVO {

    private Long tradeId;

    /** 是否发送了短信（模拟下发） */
    private Boolean smsSent;

    /** 是否同时写了站内通知（有手机号时同时走两条通道，没有手机号也至少有一条站内通知） */
    private Boolean inAppSent;

    /** 被提醒方昵称 */
    private String targetNickname;

    /** 脱敏手机号，如 138****8000；未绑定手机号时为 null */
    private String targetPhoneMasked;

    /** 弹窗正文，服务端拼好文案，避免前端各写一套 */
    private String content;

    /** 本交易累计加急次数（双方合计） */
    private Integer urgencyCount;

    /** 冷却结束时间，到点后才能再次加急 */
    private LocalDateTime nextAllowedAt;

    /** 冷却时长（分钟），供前端提示文案使用 */
    private Integer cooldownMinutes;
}
