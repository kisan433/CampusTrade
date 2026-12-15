package com.example.campus.security;

import com.example.campus.entity.User;
import com.example.campus.mapper.UserMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 每次请求回查用户时的两道校验（缺陷 A）。
 *   1) status：账号被禁用后旧 token 立即失效（原有行为，纳入回归）
 *   2) tokenVersion：改密码或退出登录后，此前签发的 token 立即失效（本次新增）
 */
class JwtAuthenticationFilterTest {

    private final JwtUtils jwtUtils =
            new JwtUtils("campus-trade-unit-test-secret-key-0123456789", 3_600_000L);
    private final UserMapper userMapper = mock(UserMapper.class);
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtUtils, userMapper);

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private User user(int status, int tokenVersion) {
        User user = new User();
        user.setId(2L);
        user.setUsername("studentA");
        user.setRole("USER");
        user.setStatus(status);
        user.setTokenVersion(tokenVersion);
        return user;
    }

    private void requestWith(String token) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/auth/me");
        if (token != null) {
            request.addHeader("Authorization", "Bearer " + token);
        }
        SecurityContextHolder.clearContext();
        filter.doFilter(request, new org.springframework.mock.web.MockHttpServletResponse(),
                new MockFilterChain());
    }

    @Test
    @DisplayName("版本号一致时正常建立登录态")
    void authenticatesWhenVersionMatches() throws Exception {
        when(userMapper.selectById(2L)).thenReturn(user(1, 2));

        requestWith(jwtUtils.generateToken(2L, "studentA", "USER", 2));

        assertThat(SecurityUtils.getCurrentUserId()).isEqualTo(2L);
    }

    @Test
    @DisplayName("改密码/退出登录后库中版本已自增，旧令牌不再建立登录态")
    void rejectsStaleTokenVersion() throws Exception {
        when(userMapper.selectById(2L)).thenReturn(user(1, 3));

        requestWith(jwtUtils.generateToken(2L, "studentA", "USER", 2));

        assertThat(SecurityUtils.getCurrentUserId()).isNull();
    }

    @Test
    @DisplayName("账号被禁用时仍然不建立登录态")
    void rejectsDisabledUser() throws Exception {
        when(userMapper.selectById(2L)).thenReturn(user(0, 2));

        requestWith(jwtUtils.generateToken(2L, "studentA", "USER", 2));

        assertThat(SecurityUtils.getCurrentUserId()).isNull();
    }

    @Test
    @DisplayName("没有令牌时不建立登录态，请求继续放行给后续授权判断")
    void passesThroughWithoutToken() throws Exception {
        requestWith(null);

        assertThat(SecurityUtils.getCurrentUserId()).isNull();
    }
}
