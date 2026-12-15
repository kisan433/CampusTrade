package com.example.campus.security;

import com.example.campus.common.Result;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 高风险接口的基础限流（SRS 27.2 / 计划书 17.8）。
 *
 * 只盯住"能被脚本反复打、代价又高"的入口：登录、注册、发布商品、创建交易、提交举报。
 * 浏览类接口不限流，避免正常翻页浏览被误伤。
 *
 * 实现是进程内滑动窗口，按「客户端 IP + 规则」分别计数：
 * 课程项目单实例部署，用内存计数即可，不引入 Redis 这类额外依赖。
 * 本过滤器由 Boot 作为普通 Servlet Filter 注册，排在 Spring Security 之后，
 * 因此受保护接口在未登录时会先被 Security 拦成 401，公开接口则正常计数。
 *
 * 客户端 IP 默认取 remoteAddr，不信任 X-Forwarded-For —— 该请求头任何客户端都能伪造，
 * 信任它就等于把限流额度送给攻击者。只有在反向代理后面（如 Nginx）才把
 * security.rate-limit.trust-proxy-headers 打开，并限定可信代理地址。
 */
@Component
public class ApiRateLimitFilter extends OncePerRequestFilter {

    /** 一条限流规则：请求方法 + 路径 + 窗口内允许次数；prefix=true 时按路径前缀匹配 */
    private record Rule(String method, String path, int limit, boolean prefix) {

        static Rule exact(String method, String path, int limit) {
            return new Rule(method, path, limit, false);
        }

        static Rule prefixed(String method, String path, int limit) {
            return new Rule(method, path, limit, true);
        }

        boolean matches(String requestMethod, String requestPath) {
            if (!method.equals(requestMethod)) {
                return false;
            }
            return prefix ? requestPath.startsWith(path) : path.equals(requestPath);
        }
    }

    /** 60 秒窗口内的允许次数 */
    private static final List<Rule> RULES = List.of(
            Rule.exact(HttpMethod.POST.name(), "/api/auth/login", 10),
            Rule.exact(HttpMethod.POST.name(), "/api/auth/register", 5),
            Rule.exact(HttpMethod.POST.name(), "/api/products", 20),
            Rule.exact(HttpMethod.POST.name(), "/api/trades", 30),
            Rule.exact(HttpMethod.POST.name(), "/api/reports", 10),
            // 图片识别要读文件 + 调多模态模型，比纯文本接口更重，单独卡得更紧
            Rule.exact(HttpMethod.POST.name(), "/api/ai/product-images", 5),
            // AI 调用有成本、且失败会拖慢页面，卡得比业务接口更紧（SRS 21 / 计划书 17.8）
            Rule.prefixed(HttpMethod.POST.name(), "/api/ai/", 10)
    );

    private static final long WINDOW_MILLIS = 60_000L;

    /** 窗口键数量超过这个值就先做一次清理；真正的兜底是下面每分钟一次的定时清理 */
    private static final int CLEANUP_THRESHOLD = 5_000;

    /** 硬上限：清理后仍然超过这个键数，就按最旧的命中时间淘汰 */
    private static final int MAX_WINDOW_KEYS = 20_000;

    private final ObjectMapper objectMapper;
    private final Map<String, Deque<Long>> windows = new ConcurrentHashMap<>();

    /** 是否信任 X-Forwarded-For；默认关闭 */
    private final boolean trustProxyHeaders;
    /** 可信代理地址白名单，仅当 remoteAddr 命中时才采用代理头 */
    private final Set<String> trustedProxies;

    public ApiRateLimitFilter(ObjectMapper objectMapper,
                              @Value("${platform.security.rate-limit.trust-proxy-headers:false}")
                              boolean trustProxyHeaders,
                              @Value("${platform.security.rate-limit.trusted-proxies:127.0.0.1,::1}")
                              String trustedProxies) {
        this.objectMapper = objectMapper;
        this.trustProxyHeaders = trustProxyHeaders;
        this.trustedProxies = Arrays.stream(trustedProxies.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Rule rule = match(request);
        if (rule != null && !tryAcquire(request, rule)) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.setHeader("Retry-After", String.valueOf(WINDOW_MILLIS / 1000));
            objectMapper.writeValue(response.getWriter(),
                    Result.error(429, "操作过于频繁，请稍后再试"));
            return;
        }
        filterChain.doFilter(request, response);
    }

    private Rule match(HttpServletRequest request) {
        String method = request.getMethod();
        String path = request.getRequestURI();
        for (Rule rule : RULES) {
            if (rule.matches(method, path)) {
                return rule;
            }
        }
        return null;
    }

    /** 滑动窗口计数：窗口内仍有配额则放行并记一次 */
    private boolean tryAcquire(HttpServletRequest request, Rule rule) {
        long now = System.currentTimeMillis();
        if (windows.size() > CLEANUP_THRESHOLD) {
            evictExpired(now);
            evictOldestUntilWithinLimit();
        }

        String key = clientIp(request) + " " + rule.method() + " " + rule.path();
        Deque<Long> hits = windows.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (hits) {
            while (!hits.isEmpty() && now - hits.peekFirst() >= WINDOW_MILLIS) {
                hits.pollFirst();
            }
            if (hits.size() >= rule.limit()) {
                return false;
            }
            hits.addLast(now);
            return true;
        }
    }

    /**
     * 每分钟清理一次过期窗口。
     * 先前的实现只在键数超过阈值时才顺手清理，低流量下只增不减；
     * 定时清理保证即使流量很小，过期窗口也会被回收。
     */
    @Scheduled(fixedDelay = WINDOW_MILLIS)
    public void evictExpiredWindows() {
        evictExpired(System.currentTimeMillis());
    }

    /** 移除已过期的窗口；限流路径与定时任务共用 */
    void evictExpired(long now) {
        windows.entrySet().removeIf(entry -> expired(entry.getValue(), now));
    }

    /** 清理后仍超过硬上限时，按最旧的命中时间淘汰，保证 Map 不会无限增长 */
    void evictOldestUntilWithinLimit() {
        if (windows.size() <= MAX_WINDOW_KEYS) {
            return;
        }
        int excess = windows.size() - MAX_WINDOW_KEYS;
        windows.entrySet().stream()
                .sorted(Comparator.comparingLong(entry -> lastHit(entry.getValue())))
                .limit(excess)
                .map(Map.Entry::getKey)
                .toList()
                .forEach(windows::remove);
    }

    private long lastHit(Deque<Long> hits) {
        synchronized (hits) {
            Long last = hits.peekLast();
            return last == null ? 0L : last;
        }
    }

    /** 当前窗口键数量，供单元测试断言清理效果 */
    int windowCount() {
        return windows.size();
    }

    private boolean expired(Deque<Long> hits, long now) {
        synchronized (hits) {
            return hits.isEmpty() || now - hits.peekLast() >= WINDOW_MILLIS;
        }
    }

    /**
     * 取客户端 IP。
     * 默认直接使用 remoteAddr；只有显式开启"信任代理头"、且请求确实来自可信代理时，
     * 才采用 X-Forwarded-For 的第一段。否则任何客户端只要加一个请求头就能换一个计数桶，
     * 按 IP 的限流形同虚设。
     */
    private String clientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        if (!trustProxyHeaders || !trustedProxies.contains(remoteAddr)) {
            return remoteAddr;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            String candidate = forwarded.split(",")[0].trim();
            if (isIpLiteral(candidate)) {
                return candidate;
            }
        }
        return remoteAddr;
    }

    /** 粗校验：只接受 IPv4/IPv6 字面量，避免把任意字符串当成桶键 */
    private boolean isIpLiteral(String value) {
        if (value.isEmpty() || value.length() > 45) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            boolean allowed = (c >= '0' && c <= '9')
                    || (c >= 'a' && c <= 'f')
                    || (c >= 'A' && c <= 'F')
                    || c == '.' || c == ':';
            if (!allowed) {
                return false;
            }
        }
        return true;
    }
}
