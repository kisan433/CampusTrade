package com.example.campus.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 分类商品占比中的一项（ECharts 饼图数据源）。
 * 口径：按分类统计全部商品（含待审核/已售出/已下架），反映发布结构，
 * 不随商品状态变化而消失。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CategoryProductStatVO {

    private Long categoryId;

    private String categoryName;

    private Long productCount;
}
