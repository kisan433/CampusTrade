package com.example.campus.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 卖家收款方式。
 * 账号是敏感数据：列表接口一律脱敏，完整账号只在交易进入 RESERVED 后
 * 对该笔交易的买家展示，并写 payment_account_view_log 留痕。
 */
@Data
@TableName("user_payment_account")
public class UserPaymentAccount {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 账号所有人（收款方） */
    private Long userId;

    /** 见 PaymentChannel */
    private String channel;

    private String accountNo;

    /** 户名，买家转账前核对 */
    private String accountName;

    private Integer isDefault;

    private Integer status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
