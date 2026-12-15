package com.example.campus.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 交易内的一条消息，可能是用户文字、方案投影或系统事件。
 */
@Data
public class TradeMessageVO {

    private Long id;

    private Long senderId;

    private String senderNickname;

    /** 见 TradeMessageType */
    private String messageType;

    private String content;

    private Long relatedProposalId;

    private LocalDateTime createdAt;
}
