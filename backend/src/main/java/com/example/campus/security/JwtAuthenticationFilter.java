package com.example.campus.security;

import com.example.campus.entity.User;
import com.example.campus.mapper.UserMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;
    private final UserMapper userMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = extractToken(request);

        if (StringUtils.hasText(token) && jwtUtils.validateToken(token)) {
            Long userId = jwtUtils.getUserIdFromToken(token);

            // 每次请求都回查用户，校验两件事：
            //   1) status：管理员禁用账号后，已签发的 token 立即失效；
            //   2) tokenVersion：用户改密码或退出登录后，此前签发的 token 立即失效。
            // JWT 无状态、服务端不维护会话，这两条是"禁用"与"凭据变更"两类场景的兜底。
            User user = userMapper.selectById(userId);
            if (user != null
                    && Integer.valueOf(1).equals(user.getStatus())
                    && matchesTokenVersion(user, token)) {
                List<SimpleGrantedAuthority> authorities = List.of(
                        new SimpleGrantedAuthority("ROLE_" + user.getRole())
                );

                LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(), user.getRole());
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(loginUser, null, authorities);
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean matchesTokenVersion(User user, String token) {
        int current = user.getTokenVersion() == null ? 0 : user.getTokenVersion();
        return current == jwtUtils.getTokenVersionFromToken(token);
    }

    private String extractToken(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}
