package com.example.campus.vo;

import lombok.Data;

import java.util.List;

/**
 * AI 图片识别出的商品信息草稿。
 *
 * 只是"建议"：前端把它填进表单，卖家确认后仍然走正常的发布接口，
 * 后端重新校验后才会落库（SRS 21.6）。
 *
 * {@code uncertainFields} 列出模型明确表示"看不出来、需要卖家确认"的字段，
 * 这些字段在 VO 里是 null，不会被自动填进表单。
 */
@Data
public class ProductDraftSuggestionVO {

    private String title;

    /** 命中现有分类时给出 ID，否则为 null，由卖家自己选 */
    private Long categoryId;

    private String categoryName;

    private String condition;

    private String usageDuration;

    private String description;

    private String defectDescription;

    private String accessoryDescription;

    /** 需要卖家自己确认的字段名，例如 ["usageDuration","defectDescription"] */
    private List<String> uncertainFields;
}
