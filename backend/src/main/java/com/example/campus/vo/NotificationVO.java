package com.example.campus.vo;

import com.example.campus.entity.Notification;
import lombok.Data;

import java.time.LocalDateTime;

/** 站内通知视图对象，顶栏铃铛与通知列表共用 */
@Data
public class NotificationVO {

    private Long id;

    private String type;

    private String title;

    private String content;

    /** 关联业务类型，前端据此决定点击后跳哪里 */
    private String bizType;

    private Long bizId;

    /** 是否已读 */
    private Boolean read;

    private LocalDateTime readAt;

    private LocalDateTime createdAt;

    public static NotificationVO from(Notification notification) {
        NotificationVO vo = new NotificationVO();
        vo.setId(notification.getId());
        vo.setType(notification.getType());
        vo.setTitle(notification.getTitle());
        vo.setContent(notification.getContent());
        vo.setBizType(notification.getBizType());
        vo.setBizId(notification.getBizId());
        vo.setRead(notification.getReadAt() != null);
        vo.setReadAt(notification.getReadAt());
        vo.setCreatedAt(notification.getCreatedAt());
        return vo;
    }
}
