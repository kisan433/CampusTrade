package com.example.campus.enums;

/**
 * 交易消息类型（计划书 10.5）
 *
 * 协商区分两类内容：自然语言沟通用 TEXT，真正改变交易状态的用结构化的
 * trade_proposal 表，PROPOSAL 类型的消息只是方案在时间线上的投影。
 */
public enum TradeMessageType {

    /** 普通文字沟通 */
    TEXT,
    /** 提出/变更交易方案的系统投影 */
    PROPOSAL,
    /** 状态变更等系统事件，如"方案已达成""交易已完成" */
    SYSTEM
    // AI_SUMMARY 预留至阶段13（AI 协商摘要），本轮不实现
}
