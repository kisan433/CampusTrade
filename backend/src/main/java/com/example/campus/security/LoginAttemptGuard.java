package com.example.campus.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录防爆破（SRS 27.2 / 计划书 17.7）。
 *
 * 口径：同一账号在失败统计窗口内连续失败达到阈值后锁定一段时间，
 * 锁定期间即使密码正确也不放行；登录成功即清零。
 *
 * 计数按用户名而不是「用户名 + IP」：撞库通常是换 IP 打同一个账号，
 * 只按 IP 限制基本拦不住。代价是攻击者可以故意把某个账号锁死，
 * 所以锁定时长刻意设得较短（默认 10 分钟），并由 {@link ApiRateLimitFilter}
 * 从 IP 维度再兜一层。
 *
 * 对不存在的用户名同样计数，锁定提示才不会变成"这个账号存在"的探测手段。
 *
 * 状态放在进程内存里：课程项目是单实例部署，不为此引入 Redis；
 * 进程重启后计数清零，将来多实例部署需换成集中式计数。
 */
@Component
public class LoginAttemptGuard {

    /** 单个账号的失败与锁定状态，计数器在 synchronized 内更新 */
    private static final class Attempt {

        /** 窗口内的失败时间戳，只保留最近若干次 */
        private final Deque<Long> failures = new ArrayDeque<>();

        /** 锁定截止时间戳，0 表示未锁定 */
        private long lockedUntil;
    }

    private final int maxFailures;
    private final long windowMillis;
    private final long lockMillis;
    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    public LoginAttemptGuard(
            @Value("${platform.security.login-max-failures:5}") int maxFailures,
            @Value("${platform.security.login-failure-window-minutes:15}") long windowMinutes,
            @Value("${platform.security.login-lock-minutes:10}") long lockMinutes) {
        this.maxFailures = Math.max(1, maxFailures);
        this.windowMillis = Duration.ofMinutes(Math.max(1, windowMinutes)).toMillis();
        this.lockMillis = Duration.ofMinutes(Math.max(1, lockMinutes)).toMillis();
    }

    /** 剩余锁定时间（分钟，向上取整）；返回 0 表示当前未锁定 */
    public long remainingLockMinutes(String username) {
        Attempt attempt = attempts.get(normalize(username));
        if (attempt == null) {
            return 0;
        }
        synchronized (attempt) {
            long remaining = attempt.lockedUntil - System.currentTimeMillis();
            if (remaining <= 0) {
                attempt.lockedUntil = 0;
                // 锁定期已过且窗口内没有残留失败记录，顺手回收这个键
                if (attempt.failures.isEmpty()) {
                    attempts.remove(normalize(username), attempt);
                }
                return 0;
            }
            return (remaining + 59_999L) / 60_000L;
        }
    }

    /** 记录一次登录失败；达到阈值则进入锁定并清空失败计数 */
    public void recordFailure(String username) {
        long now = System.currentTimeMillis();
        Attempt attempt = attempts.computeIfAbsent(normalize(username), key -> new Attempt());
        synchronized (attempt) {
            while (!attempt.failures.isEmpty() && now - attempt.failures.peekFirst() > windowMillis) {
                attempt.failures.pollFirst();
            }
            attempt.failures.addLast(now);
            if (attempt.failures.size() >= maxFailures) {
                attempt.lockedUntil = now + lockMillis;
                attempt.failures.clear();
            }
        }
    }

    /** 登录成功：该账号的失败与锁定状态一并清零 */
    public void clear(String username) {
        attempts.remove(normalize(username));
    }

    private String normalize(String username) {
        return username == null ? "" : username.trim().toLowerCase();
    }
}
