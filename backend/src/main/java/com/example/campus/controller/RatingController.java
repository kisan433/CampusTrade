package com.example.campus.controller;

import com.example.campus.common.PageResult;
import com.example.campus.common.Result;
import com.example.campus.dto.RatingCreateRequest;
import com.example.campus.security.SecurityUtils;
import com.example.campus.service.SellerRatingService;
import com.example.campus.vo.RatingVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 交易互评（SRS 10 扩展为双向）。
 * 两个接口分属不同资源路径，故不设类级 @RequestMapping：
 * 查询挂在用户下（交易前查看对方信用），提交挂在交易下（评价资格源于交易）。
 */
@RestController
@RequiredArgsConstructor
public class RatingController {

    private final SellerRatingService sellerRatingService;

    /** 某用户收到的评价列表，分页返回，游客可访问。as=SELLER（默认）为作为卖家收到的，as=BUYER 为作为买家收到的 */
    @GetMapping("/api/users/{userId}/ratings")
    public Result<PageResult<RatingVO>> ratings(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "SELLER") String as,
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size) {
        if ("BUYER".equalsIgnoreCase(as)) {
            return Result.success(sellerRatingService.pageBuyerRatings(userId, current, size));
        }
        return Result.success(sellerRatingService.pageSellerRatings(userId, current, size));
    }

    /** 交易互评：买家评卖家或卖家评买家。资格由 Service 校验：必须是本交易一方、交易已完成、且本人未评价过 */
    @PostMapping("/api/trades/{tradeId}/rating")
    public Result<Long> create(@PathVariable Long tradeId,
                              @Valid @RequestBody RatingCreateRequest request) {
        return Result.success(
                sellerRatingService.createRating(SecurityUtils.requireCurrentUserId(), tradeId, request));
    }
}
