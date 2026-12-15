package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.campus.entity.User;
import com.example.campus.mapper.UserMapper;
import com.example.campus.service.UserStatsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 履约统计实现：全部走"整型列自增"的条件更新，不在应用层读-改-写。
 *
 * 这样做的理由与项目里其他并发敏感写路径一致：
 * 读-改-写在并发下会丢更新，而 {@code col = col + 1} 由数据库保证原子性。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserStatsServiceImpl implements UserStatsService {

    private final UserMapper userMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recordDisputeResolved(Long buyerId, Long sellerId, Long loserId) {
        increment(buyerId, "dispute_total_count = dispute_total_count + 1");
        increment(sellerId, "dispute_total_count = dispute_total_count + 1");
        if (loserId != null) {
            increment(loserId, "dispute_lost_count = dispute_lost_count + 1");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recordNoShow(Long userId) {
        increment(userId, "no_show_count = no_show_count + 1");
    }

    /**
     * 自增用户表上的统计列。
     * 用户不存在时只记日志不抛异常——统计是裁决的附带动作，
     * 不该因为它失败而把管理员的裁决整体回滚。
     */
    private void increment(Long userId, String setSql) {
        if (userId == null) {
            return;
        }
        try {
            userMapper.update(null, new LambdaUpdateWrapper<User>()
                    .eq(User::getId, userId)
                    .setSql(setSql));
        } catch (Exception e) {
            log.warn("更新用户履约统计失败 userId={} set={} err={}", userId, setSql, e.getMessage());
        }
    }
}
