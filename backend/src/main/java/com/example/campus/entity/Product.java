package com.example.campus.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("product")
public class Product {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 卖家ID */
    private Long userId;

    private Long categoryId;

    private String title;

    private String description;

    private BigDecimal price;

    /**
     * 成色。condition 是 MySQL 8 保留字，必须用反引号包裹，
     * 否则 MyBatis-Plus 生成的 SQL 会语法报错。
     */
    @TableField("`condition`")
    private String condition;

    /** 使用时长 */
    private String usageDuration;

    /** 瑕疵说明 */
    private String defectDescription;

    /** 配件情况 */
    private String accessoryDescription;

    /** 原包装: 1=有, 0=无 */
    private Integer originalPackage;

    /** 是否议价: 1=可议价, 0=不议价 */
    private Integer negotiable;

    private Long campusId;

    /** 交易地点说明 */
    private String locationText;

    /** 见 ProductStatus */
    private String status;

    /** 审核拒绝原因 */
    private String rejectReason;

    /** 审核退回时给出的修改意见，与拒绝原因一起展示给卖家 */
    private String rejectAdvice;

    private Integer viewCount;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
