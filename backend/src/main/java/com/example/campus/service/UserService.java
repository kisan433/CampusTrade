package com.example.campus.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.campus.common.PageResult;
import com.example.campus.dto.AdminUserQueryRequest;
import com.example.campus.dto.LoginRequest;
import com.example.campus.dto.LoginResponse;
import com.example.campus.dto.PasswordUpdateRequest;
import com.example.campus.dto.ProfileUpdateRequest;
import com.example.campus.dto.RegisterRequest;
import com.example.campus.entity.User;
import com.example.campus.vo.AdminUserVO;
import com.example.campus.vo.UserVO;

public interface UserService extends IService<User> {

    void register(RegisterRequest request);

    LoginResponse login(LoginRequest request);

    UserVO getCurrentUser(Long userId);

    User getUserByUsername(String username);

    UserVO updateProfile(Long userId, ProfileUpdateRequest request);

    void updatePassword(Long userId, PasswordUpdateRequest request);

    /**
     * 退出登录。
     * JWT 无状态，服务端不维护会话，这里通过自增 tokenVersion 让该账号
     * 已签发的全部 token 失效（等价于"全端下线"）。
     */
    void logout(Long userId);

    /** 管理端用户列表，可按关键词、角色、状态筛选（SRS 24 用户管理） */
    PageResult<AdminUserVO> pageForAdmin(AdminUserQueryRequest query);

    /**
     * 管理端启用/禁用账号。
     * operatorId 由服务端取当前登录管理员，用于拦截"管理员禁用自己"这类自锁操作。
     */
    void updateStatusForAdmin(Long operatorId, Long userId, Integer status);
}
