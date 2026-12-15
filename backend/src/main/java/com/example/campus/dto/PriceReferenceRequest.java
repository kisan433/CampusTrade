package com.example.campus.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 价格参考入参（SRS 21.4）。
 *
 * 商品详情页传 productId；发布 / 编辑页还没有商品记录，传标题、分类与成色。
 * 两种入口最终都会做同一套统计与检索。
 */
@Data
public class PriceReferenceRequest {

    private Long productId;

    @Size(max = 100, message = "商品名称过长")
    private String title;

    private Long categoryId;

    @Size(max = 20, message = "成色过长")
    private String condition;
}
