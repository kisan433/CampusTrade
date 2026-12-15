package com.example.campus.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 收款账号查看留痕：谁在什么时候、在哪笔交易里看过完整账号 */
@Data
@TableName("payment_account_view_log")
public class PaymentAccountViewLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long accountId;

    private Long tradeId;

    private Long viewerId;

    private LocalDateTime createdAt;
}
