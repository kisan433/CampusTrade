package com.example.campus.controller;

import com.example.campus.common.PageResult;
import com.example.campus.common.Result;
import com.example.campus.security.SecurityUtils;
import com.example.campus.service.NotificationService;
import com.example.campus.vo.NotificationVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 站内通知（顶栏铃铛）。
 * 接收人一律取自登录态，不接受请求参数指定，避免读到别人的通知。
 */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    /** 我的通知列表，unreadOnly=true 只看未读 */
    @GetMapping
    public Result<PageResult<NotificationVO>> mine(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size) {
        return Result.success(notificationService.pageMine(
                SecurityUtils.requireCurrentUserId(), unreadOnly, current, size));
    }

    /** 未读数，供顶栏红点短轮询 */
    @GetMapping("/unread-count")
    public Result<Long> unreadCount() {
        return Result.success(notificationService.countUnread(SecurityUtils.requireCurrentUserId()));
    }

    @PostMapping("/{id}/read")
    public Result<Void> markRead(@PathVariable Long id) {
        notificationService.markRead(SecurityUtils.requireCurrentUserId(), id);
        return Result.success();
    }

    @PostMapping("/read-all")
    public Result<Long> markAllRead() {
        return Result.success(notificationService.markAllRead(SecurityUtils.requireCurrentUserId()));
    }
}
