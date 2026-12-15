package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.campus.common.PageResult;
import com.example.campus.entity.Notification;
import com.example.campus.exception.BusinessException;
import com.example.campus.mapper.NotificationMapper;
import com.example.campus.service.NotificationService;
import com.example.campus.vo.NotificationVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl extends ServiceImpl<NotificationMapper, Notification>
        implements NotificationService {

    @Override
    public void notify(Long userId, String type, String title, String content, String bizType, Long bizId) {
        if (userId == null) {
            return;
        }
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(type);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setBizType(bizType);
        notification.setBizId(bizId);
        this.save(notification);
    }

    @Override
    public PageResult<NotificationVO> pageMine(Long userId, boolean unreadOnly, long current, long size) {
        LambdaQueryWrapper<Notification> wrapper = new LambdaQueryWrapper<>();
        // 接收人由服务端强制，避免拿别人的通知列表
        wrapper.eq(Notification::getUserId, userId)
                .isNull(unreadOnly, Notification::getReadAt)
                .orderByDesc(Notification::getCreatedAt)
                .orderByDesc(Notification::getId);

        Page<Notification> page = this.page(
                new Page<>(PageResult.normalizeCurrent(current), PageResult.normalizeSize(size)),
                wrapper);
        List<NotificationVO> records = page.getRecords().stream().map(NotificationVO::from).toList();
        return PageResult.of(page, records);
    }

    @Override
    public Long countUnread(Long userId) {
        LambdaQueryWrapper<Notification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Notification::getUserId, userId)
                .isNull(Notification::getReadAt);
        return this.count(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markRead(Long userId, Long notificationId) {
        // 条件更新同时完成两件事：归属校验（只能改自己的）+ 幂等（已读的不重复改）
        int rows = this.baseMapper.update(null, new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getId, notificationId)
                .eq(Notification::getUserId, userId)
                .isNull(Notification::getReadAt)
                .set(Notification::getReadAt, LocalDateTime.now()));
        if (rows == 0) {
            Notification existing = notificationId == null ? null : this.getById(notificationId);
            if (existing == null || !userId.equals(existing.getUserId())) {
                throw new BusinessException(403, "通知不存在或无权操作");
            }
            // 走到这里说明本来就已读，视为成功，前端不必处理这个分支
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long markAllRead(Long userId) {
        int rows = this.baseMapper.update(null, new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .isNull(Notification::getReadAt)
                .set(Notification::getReadAt, LocalDateTime.now()));
        return (long) rows;
    }
}
