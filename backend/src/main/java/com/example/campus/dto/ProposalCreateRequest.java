package com.example.campus.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 一轮交易方案。发起交易时的首个方案与协商中的后续方案共用此结构。
 *
 * 价格只是买方的提议，最终成交价由后端在接受方案时从被接受的方案读取并快照，
 * 绝不直接信任前端提交的金额（SRS 18）。
 */
@Data
public class ProposalCreateRequest {

    @NotNull(message = "提议价格不能为空")
    @DecimalMin(value = "0.01", message = "提议价格必须大于0")
    private BigDecimal price;

    /** 预设校园交易点ID，与 locationText 至少提供一个 */
    private Long campusLocationId;

    @Size(max = 100, message = "地点说明不能超过100字")
    private String locationText;

    @NotNull(message = "请选择交易日期")
    @FutureOrPresent(message = "交易日期不能早于今天")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate tradeDate;

    @NotNull(message = "请选择开始时间")
    @JsonFormat(pattern = "HH:mm:ss")
    private LocalTime tradeTimeStart;

    @JsonFormat(pattern = "HH:mm:ss")
    private LocalTime tradeTimeEnd;

    @Size(max = 500, message = "留言不能超过500字")
    private String message;

    /** 约定的支付渠道（见 PaymentChannel），为空表示未约定，采用默认：线上渠道、当面付 */
    @Size(max = 20, message = "支付渠道不合法")
    private String payChannel;

    /** 约定的付款时机（见 PayTiming） */
    @Size(max = 20, message = "付款时机不合法")
    private String payTiming;

    /**
     * 约定的定金或订金金额；为空表示全款。
     * 注意定金与订金法律效果不同，平台只记录金额并由前端提示两者区别。
     */
    private BigDecimal depositAmount;
}
