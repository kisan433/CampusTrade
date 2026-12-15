package com.example.campus.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    private String password;

    private String nickname;

    private String avatar;

    private String phone;

    private String role;

    private Integer status;

    /**
     * 令牌版本：改密码或退出登录时自增。
     * JWT 是无状态的，服务端不维护会话，靠"签发时写进 claim、校验时与库中比对"
     * 来让旧 token 立即失效（见 JwtAuthenticationFilter）。
     */
    private Integer tokenVersion;

    /**
     * 履约统计：被管理员裁定"未履约"的累计次数
     * （例如裁定退款成立且原因指向卖家未交付，或买家未到场）。
     *
     * 存在的意义是识别惯犯：单笔争议往往证不出谁在撒谎，
     * 但"同一个人反复出现在同类争议里"是可用的模式证据。
     */
    private Integer noShowCount;

    /** 争议统计：累计参与争议的次数（分母） */
    private Integer disputeTotalCount;

    /** 争议统计：被裁定败诉的累计次数（分子） */
    private Integer disputeLostCount;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
