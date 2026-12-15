package com.example.campus.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品列表项。刻意保持精简，不含描述与瑕疵等长文本，
 * 也在这里就做掉了密码等无关字段的裁剪。
 */
@Data
public class ProductListVO {

    private Long id;

    private String title;

    private BigDecimal price;

    /** 成色 */
    private String condition;

    /** 是否可议价 */
    private Integer negotiable;

    /** 封面图，无图时为 null */
    private String coverImage;

    private Long categoryId;

    private String categoryName;

    private Long sellerId;

    private String sellerNickname;

    private String status;

    private Integer viewCount;

    private LocalDateTime createdAt;
}
