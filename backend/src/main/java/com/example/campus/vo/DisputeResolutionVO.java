package com.example.campus.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 裁决留痕行，管理端展示处理历史 */
@Data
public class DisputeResolutionVO {

    private Long id;

    private String conclusion;

    private BigDecimal refundAmount;

    private String reason;

    private String extraAction;

    private String refundStatusBefore;

    private String refundStatusAfter;

    private Long handlerId;

    private String handlerNickname;

    private LocalDateTime createdAt;
}
