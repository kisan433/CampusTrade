package com.example.campus.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 多平台检索到的一条价格线索（方案 A）。
 * price 可能为空——网页摘要里不一定带价格，前端照实展示，不做推测。
 */
@Data
public class WebPriceItemVO {

    private String title;

    /** 从标题/摘要里抽到的价格，抽不到就是 null */
    private BigDecimal price;

    private String site;

    private String url;

    private String snippet;
}
