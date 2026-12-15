package com.example.campus.controller;

import com.example.campus.common.Result;
import com.example.campus.dto.LoginRequest;
import com.example.campus.dto.LoginResponse;
import com.example.campus.dto.RegisterRequest;
import com.example.campus.security.SecurityUtils;
import com.example.campus.service.UserService;
import com.example.campus.vo.UserVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;

    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterRequest request) {
        userService.register(request);
        return Result.success();
    }

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.success(userService.login(request));
    }

    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.success(userService.getCurrentUser(SecurityUtils.requireCurrentUserId()));
    }

    /**
     * 退出登录。
     * JWT 无状态，服务端不维护会话，前端仍会丢弃本地 token；
     * 这里额外自增 tokenVersion，使该账号此前签发的 token 一并失效，
     * 因此语义是"退出所有设备"。未携带有效令牌时按未登录处理，不报错。
     */
    @PostMapping("/logout")
    public Result<Void> logout() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId != null) {
            userService.logout(userId);
        }
        return Result.success();
    }
}
