package com.example.campus.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("report")
public class Report {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long reporterId;

    /** 见 ReportType */
    private String reportType;

    private Long productId;

    private Long tradeId;

    private Long ratingId;

    private String reason;

    private String description;

    /** 管理员填写或系统生成的默认处理结论 */
    private String handleResult;

    private Long handlerId;

    private LocalDateTime handledAt;

    /** 见 ReportStatus：PENDING/PROCESSING/REJECTED/RESOLVED */
    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
