package com.example.campus.vo;

import com.example.campus.entity.User;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理端用户列表行。
 * 与 UserVO 的区别：多出 status（启用/禁用开关需要），
 * 同样不含 password 字段，从结构上杜绝密文泄露。
 */
@Data
public class AdminUserVO {

    private Long id;

    private String username;

    private String nickname;

    private String avatar;

    private String phone;

    private String role;

    /** 1=启用, 0=禁用 */
    private Integer status;

    private LocalDateTime createdAt;

    public static AdminUserVO from(User user) {
        AdminUserVO vo = new AdminUserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());
        vo.setPhone(user.getPhone());
        vo.setRole(user.getRole());
        vo.setStatus(user.getStatus());
        vo.setCreatedAt(user.getCreatedAt());
        return vo;
    }
}
