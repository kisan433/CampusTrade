package com.example.campus.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内通知。
 *
 * 平台用短轮询且用户不一定停留在相关页面，短信之外还需要一条只读不丢的站内消息，
 * 由顶栏未读数兜底（SRS 15 / 计划书 4.3 的提醒通道）。
 * type + bizType/bizId 做成通用结构，交易、举报、审核通知都能复用同一张表。
 */
@Data
@TableName("notification")
public class Notification {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 接收人ID */
    private Long userId;

    /** 见 NotificationType */
    private String type;

    private String title;

    private String content;

    /** 关联业务类型：TRADE / REPORT / PRODUCT */
    private String bizType;

    /** 关联业务ID，前端据此跳转 */
    private Long bizId;

    /** 已读时间，NULL 表示未读 */
    private LocalDateTime readAt;

    private LocalDateTime createdAt;
}
