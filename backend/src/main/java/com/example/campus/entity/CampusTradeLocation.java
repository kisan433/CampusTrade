package com.example.campus.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("campus_trade_location")
public class CampusTradeLocation {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 校区 */
    private String campus;

    /** 区域，如生活区/教学区 */
    private String area;

    private String name;

    private String description;

    private Integer sort;

    /** 1=启用, 0=停用 */
    private Integer status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
