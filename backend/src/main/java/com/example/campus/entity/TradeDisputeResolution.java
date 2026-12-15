package com.example.campus.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 管理员争议裁决留痕：同一争议可多次处理，历史完整保留 */
@Data
@TableName("trade_dispute_resolution")
public class TradeDisputeResolution {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tradeId;

    private Long handlerId;

    /** 见 DisputeConclusion */
    private String conclusion;

    /** 裁定退款金额，可小于成交价 */
    private BigDecimal refundAmount;

    private String reason;

    /** 见 DisputeExtraAction */
    private String extraAction;

    private String refundStatusBefore;

    private String refundStatusAfter;

    private LocalDateTime createdAt;
}
