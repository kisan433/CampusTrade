package com.example.campus.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 校园交易预约（SRS 16）。方案达成后生成，双方按此到场。
 */
@Data
public class AppointmentVO {

    private Long id;

    private Long tradeId;

    private String campus;

    private String area;

    /** 交易点名称 */
    private String locationName;

    /** 地点说明，预设点的描述或用户自定义文字 */
    private String locationText;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate tradeDate;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime startTime;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime endTime;

    /** 见 AppointmentStatus */
    private String status;
}
