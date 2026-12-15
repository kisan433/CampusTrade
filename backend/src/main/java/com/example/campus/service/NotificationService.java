package com.example.campus.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.campus.common.PageResult;
import com.example.campus.entity.Notification;
import com.example.campus.vo.NotificationVO;

public interface NotificationService extends IService<Notification> {

    /**
     * 写入一条站内通知。
     * 只做插入、不抛业务异常：通知失败不应该拖垮触发它的主流程
     * （例如加急提醒已经发出，站内消息写失败也不能让用户看到报错）。
     */
    void notify(Long userId, String type, String title, String content, String bizType, Long bizId);

    /** 我的通知，可按未读过滤。接收人由服务端强制，不接受调用方指定 */
    PageResult<NotificationVO> pageMine(Long userId, boolean unreadOnly, long current, long size);

    /** 未读数，顶栏红点用；刻意做成轻量接口，方便前端短轮询 */
    Long countUnread(Long userId);

    /** 标记单条已读 */
    void markRead(Long userId, Long notificationId);

    /** 全部标记已读，返回本次影响的条数 */
    Long markAllRead(Long userId);
}
