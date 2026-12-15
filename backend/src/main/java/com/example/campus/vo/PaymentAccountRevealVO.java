package com.example.campus.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 完整收款账号（仅该笔交易的买家可获取，且每次获取都会留痕） */
@Data
public class PaymentAccountRevealVO {

    private Long id;

    private String channel;

    private String channelLabel;

    /** 完整账号 */
    private String accountNo;

    private String accountName;

    /** 本次查看时间，前端提示"已记录查看行为" */
    private LocalDateTime viewedAt;
}
