package com.example.campus.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 高风险接口限流（SRS 27.2 / 计划书 17.8）。
 * 直接用 Spring 的 Mock 请求走过滤器，不启动容器、不连数据库。
 */
class ApiRateLimitFilterTest {

    /** 默认口径：不信任代理头（与线上默认一致） */
    private final ApiRateLimitFilter filter =
            new ApiRateLimitFilter(new ObjectMapper(), false, "127.0.0.1,::1");

    private MockHttpServletResponse call(String method, String path) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    private MockHttpServletResponse callWithForwardedFor(String method, String path,
                                                         String forwardedFor,
                                                         ApiRateLimitFilter target) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.addHeader("X-Forwarded-For", forwardedFor);
        MockHttpServletResponse response = new MockHttpServletResponse();
        target.doFilter(request, response, new MockFilterChain());
        return response;
    }

    private void callTimes(String method, String path, int times) throws Exception {
        for (int i = 0; i < times; i++) {
            call(method, path);
        }
    }

    @Test
    @DisplayName("登录接口 60 秒内前 10 次放行，第 11 次返回 429")
    void limitsLoginEndpoint() throws Exception {
        callTimes("POST", "/api/auth/login", 10);

        MockHttpServletResponse limited = call("POST", "/api/auth/login");

        assertThat(limited.getStatus()).isEqualTo(429);
        assertThat(limited.getHeader("Retry-After")).isEqualTo("60");
        assertThat(limited.getContentAsString()).contains("429").contains("操作过于频繁");
    }

    @Test
    @DisplayName("注册接口的阈值更紧：第 6 次就被拦下")
    void limitsRegisterEndpoint() throws Exception {
        callTimes("POST", "/api/auth/register", 5);

        assertThat(call("POST", "/api/auth/register").getStatus()).isEqualTo(429);
    }

    @Test
    @DisplayName("浏览类接口不在规则内，连续请求不会被限流")
    void doesNotLimitBrowsingEndpoints() throws Exception {
        callTimes("GET", "/api/products", 30);
        callTimes("GET", "/api/categories", 30);

        assertThat(call("GET", "/api/products").getStatus()).isEqualTo(200);
        assertThat(call("GET", "/api/categories").getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("限流按客户端 IP 分别计数")
    void countsPerClientIp() throws Exception {
        callTimes("POST", "/api/auth/login", 10);

        MockHttpServletRequest otherClient = new MockHttpServletRequest("POST", "/api/auth/login");
        otherClient.setRemoteAddr("10.0.0.9");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(otherClient, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("AI 接口按路径前缀共享额度，超过 10 次/分钟后拦下")
    void limitsAiEndpointsByPrefix() throws Exception {
        callTimes("POST", "/api/ai/trades/12/summary", 10);

        // 前缀规则的键是「IP + 规则」，因此不同 AI 子路径共享同一份额度
        assertThat(call("POST", "/api/ai/price-reference").getStatus()).isEqualTo(429);
    }

    @Test
    @DisplayName("图片识别接口的额度比其它 AI 接口更紧：5 次/分钟")
    void imageEndpointHasTighterLimit() throws Exception {
        callTimes("POST", "/api/ai/product-images", 5);

        assertThat(call("POST", "/api/ai/product-images").getStatus()).isEqualTo(429);
    }

    @Test
    @DisplayName("默认不信任 X-Forwarded-For：伪造请求头换不到新的计数桶")
    void ignoresForwardedHeaderByDefault() throws Exception {
        for (int i = 0; i < 10; i++) {
            callWithForwardedFor("POST", "/api/auth/login", "1.2.3." + i, filter);
        }

        // 换一个伪造来源，仍应被同一个桶拦下
        assertThat(callWithForwardedFor("POST", "/api/auth/login", "9.9.9.9", filter).getStatus())
                .isEqualTo(429);
    }

    @Test
    @DisplayName("开启信任代理头且来源是可信代理时，才按 X-Forwarded-For 分别计数")
    void honoursForwardedHeaderForTrustedProxy() throws Exception {
        // 默认 remoteAddr 是 127.0.0.1，落在可信代理白名单里
        ApiRateLimitFilter trusting =
                new ApiRateLimitFilter(new ObjectMapper(), true, "127.0.0.1");

        for (int i = 0; i < 10; i++) {
            callWithForwardedFor("POST", "/api/auth/login", "1.2.3.4", trusting);
        }

        assertThat(callWithForwardedFor("POST", "/api/auth/login", "1.2.3.4", trusting).getStatus())
                .isEqualTo(429);
        // 换成另一个真实来源仍应放行
        assertThat(callWithForwardedFor("POST", "/api/auth/login", "5.6.7.8", trusting).getStatus())
                .isEqualTo(200);
    }

    @Test
    @DisplayName("来源不在可信代理白名单时，即使开了开关也不采用该请求头")
    void ignoresForwardedHeaderFromUntrustedProxy() throws Exception {
        ApiRateLimitFilter trusting =
                new ApiRateLimitFilter(new ObjectMapper(), true, "10.0.0.1");

        for (int i = 0; i < 10; i++) {
            callWithForwardedFor("POST", "/api/auth/login", "1.2.3." + i, trusting);
        }

        assertThat(callWithForwardedFor("POST", "/api/auth/login", "9.9.9.9", trusting).getStatus())
                .isEqualTo(429);
    }

    @Test
    @DisplayName("过期窗口会被清理，低流量下 Map 不再只增不减")
    void evictsExpiredWindows() throws Exception {
        call("POST", "/api/auth/login");
        assertThat(filter.windowCount()).isEqualTo(1);

        filter.evictExpired(System.currentTimeMillis() + 61_000);

        assertThat(filter.windowCount()).isZero();
    }
}
