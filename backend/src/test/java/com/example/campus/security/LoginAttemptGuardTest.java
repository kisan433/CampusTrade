package com.example.campus.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 登录防爆破（SRS 27.2 / 计划书 17.7）：
 * 构造参数与 application.yml 的默认值一致：15 分钟内连续失败 5 次锁定 10 分钟。
 */
class LoginAttemptGuardTest {

    private static final String USERNAME = "studentA";

    private final LoginAttemptGuard guard = new LoginAttemptGuard(5, 15, 10);

    private void failTimes(String username, int times) {
        for (int i = 0; i < times; i++) {
            guard.recordFailure(username);
        }
    }

    @Test
    @DisplayName("未达到阈值时不锁定")
    void doesNotLockBelowThreshold() {
        failTimes(USERNAME, 4);

        assertThat(guard.remainingLockMinutes(USERNAME)).isZero();
    }

    @Test
    @DisplayName("连续失败达到阈值后锁定，剩余时长在锁定时长内")
    void locksAfterThreshold() {
        failTimes(USERNAME, 5);

        assertThat(guard.remainingLockMinutes(USERNAME)).isBetween(1L, 10L);
    }

    @Test
    @DisplayName("锁定只影响该账号，其它账号不受影响")
    void lockIsPerAccount() {
        failTimes(USERNAME, 5);

        assertThat(guard.remainingLockMinutes(USERNAME)).isPositive();
        assertThat(guard.remainingLockMinutes("studentB")).isZero();
    }

    @Test
    @DisplayName("登录成功清零后重新计数，不会累积到阈值")
    void clearResetsFailureCount() {
        failTimes(USERNAME, 4);
        guard.clear(USERNAME);
        failTimes(USERNAME, 4);

        assertThat(guard.remainingLockMinutes(USERNAME)).isZero();
    }

    @Test
    @DisplayName("用户名大小写与首尾空格归一化后视为同一账号")
    void normalizesUsername() {
        failTimes(" StudentA ", 5);

        assertThat(guard.remainingLockMinutes("studenta")).isBetween(1L, 10L);
    }
}
