package com.example.campus.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 商品详情（SRS 9）。含完整二手属性、图集、卖家信用，
 * 以及当前登录用户是否已收藏，供详情页直接渲染收藏按钮状态。
 */
@Data
public class ProductDetailVO {

    private Long id;

    private String title;

    private String description;

    private BigDecimal price;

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

    private String locationText;

    private String status;

    /** 审核拒绝原因，仅商品作者与管理员需要看到 */
    private String rejectReason;

    /** 审核退回时的修改意见，与拒绝原因同样只对商品作者与管理员可见 */
    private String rejectAdvice;

    private Integer viewCount;

    private LocalDateTime createdAt;

    private Long categoryId;

    private String categoryName;

    /** 按 sort 升序的完整图集 */
    private List<String> images;

    /** 卖家信用，买家发起交易前即可查看（SRS 10.3） */
    private SellerCreditVO seller;

    /** 当前登录用户是否已收藏，未登录为 false */
    private Boolean favorited;

    /** 当前登录用户是否就是卖家，前端据此隐藏"发起交易"按钮 */
    private Boolean ownedByCurrentUser;
}
