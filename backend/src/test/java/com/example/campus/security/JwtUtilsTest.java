package com.example.campus.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 令牌版本（缺陷 A 的修复点）。
 * JWT 无状态，服务端靠"签发时写版本号、校验时与库中比对"让旧 token 失效。
 */
class JwtUtilsTest {

    /** HS256 要求密钥不短于 256 位，这里是一段固定的测试密钥 */
    private final JwtUtils jwtUtils =
            new JwtUtils("campus-trade-unit-test-secret-key-0123456789", 3_600_000L);

    @Test
    @DisplayName("令牌携带版本号，解析后与签发时一致")
    void carriesTokenVersion() {
        String token = jwtUtils.generateToken(7L, "studentA", "USER", 3);

        assertThat(jwtUtils.getTokenVersionFromToken(token)).isEqualTo(3);
        assertThat(jwtUtils.getUserIdFromToken(token)).isEqualTo(7L);
        assertThat(jwtUtils.getRoleFromToken(token)).isEqualTo("USER");
    }

    @Test
    @DisplayName("版本号为 null 时按 0 处理，兼容改造前签发的旧令牌")
    void treatsNullVersionAsZero() {
        String token = jwtUtils.generateToken(1L, "admin", "ADMIN", null);

        assertThat(jwtUtils.getTokenVersionFromToken(token)).isZero();
    }

    @Test
    @DisplayName("令牌能通过签名校验，篡改后校验失败")
    void detectsTamperedToken() {
        String token = jwtUtils.generateToken(7L, "studentA", "USER", 0);

        assertThat(jwtUtils.validateToken(token)).isTrue();
        assertThat(jwtUtils.validateToken(token + "x")).isFalse();
    }
}
