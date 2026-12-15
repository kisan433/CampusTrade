package com.example.campus.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("trade_message")
public class TradeMessage {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tradeId;

    /** 发送者ID，系统消息为 null */
    private Long senderId;

    /** 见 TradeMessageType */
    private String messageType;

    private String content;

    private Long relatedProposalId;

    private LocalDateTime createdAt;
}
