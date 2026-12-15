package com.example.campus.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 交易预约：双方就方案达成一致后生成的正式校园预约。
 * UNIQUE(trade_id) 保证一个交易只有一个预约。
 */
@Data
@TableName("trade_appointment")
public class TradeAppointment {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tradeId;

    private Long campusLocationId;

    private String locationText;

    private LocalDate tradeDate;

    private LocalTime startTime;

    private LocalTime endTime;

    /** 见 AppointmentStatus */
    private String status;

    /** 预约阶段：TRADE=交易预约，RETURN=退货约定 */
    private String phase;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
