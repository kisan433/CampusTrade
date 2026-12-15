package com.example.campus.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.campus.common.PageResult;
import com.example.campus.dto.RatingCreateRequest;
import com.example.campus.entity.SellerRating;
import com.example.campus.vo.RatingVO;
import com.example.campus.vo.SellerCreditVO;

public interface SellerRatingService extends IService<SellerRating> {

    /** 用户作为卖家积累的信用，商品详情页与协商页都要展示 */
    SellerCreditVO getSellerCredit(Long sellerId);

    /** 用户作为买家积累的信用（卖家写的评价聚合） */
    SellerCreditVO getBuyerCredit(Long buyerId);

    /** 用户作为卖家收到的评价列表，按时间倒序（SRS 10.3：优先展示最近评价） */
    PageResult<RatingVO> pageSellerRatings(Long sellerId, long current, long size);

    /** 用户作为买家收到的评价列表，按时间倒序 */
    PageResult<RatingVO> pageBuyerRatings(Long buyerId, long current, long size);

    /** 交易互评：买家评卖家或卖家评买家，资格校验见实现，唯一约束兜住并发重复提交 */
    Long createRating(Long userId, Long tradeId, RatingCreateRequest request);

    /** 该交易是否已被指定角色的一方评价过 */
    boolean hasRated(Long tradeId, String raterRole);

    /** 取某笔交易买家写的评价，没有则返回 null */
    RatingVO getRatingByTrade(Long tradeId);
}
