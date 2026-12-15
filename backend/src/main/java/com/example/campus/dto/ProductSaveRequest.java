package com.example.campus.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商品发布与编辑共用。编辑时后端会重新校验归属权，不接受前端传入 userId。
 */
@Data
public class ProductSaveRequest {

    @NotBlank(message = "商品名称不能为空")
    @Size(max = 100, message = "商品名称不能超过100字")
    private String title;

    @NotNull(message = "请选择商品分类")
    private Long categoryId;

    @NotNull(message = "商品价格不能为空")
    @DecimalMin(value = "0.01", message = "商品价格必须大于0")
    @DecimalMax(value = "99999.99", message = "商品价格不能超过99999.99元")
    private BigDecimal price;

    /** 成色白名单，六个取值见 SRS 7.1，前端下拉选项需与此保持同步 */
    @NotBlank(message = "请选择商品成色")
    @Pattern(regexp = "^(全新|99新|95新|[1-9]成新|7成新及以下)$", message = "成色取值不合法")
    private String condition;

    @Size(max = 50, message = "使用时长描述过长")
    private String usageDuration;

    @Size(max = 5000, message = "商品描述过长")
    private String description;

    @Size(max = 5000, message = "瑕疵说明过长")
    private String defectDescription;

    @Size(max = 255, message = "配件说明过长")
    private String accessoryDescription;

    @Min(value = 0, message = "原包装取值不合法")
    @Max(value = 1, message = "原包装取值不合法")
    private Integer originalPackage;

    @Min(value = 0, message = "是否议价取值不合法")
    @Max(value = 1, message = "是否议价取值不合法")
    private Integer negotiable;

    private Long campusId;

    @Size(max = 100, message = "交易地点说明过长")
    private String locationText;

    /** 图片地址列表，第一张为封面。上限见 upload.max-count（计划书 17.6：单商品 ≤ 5 张） */
    @Size(max = 5, message = "商品图片最多5张")
    private List<String> imageUrls;
}
