package com.example.campus.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.campus.common.PageResult;
import com.example.campus.dto.AdminRatingQueryRequest;
import com.example.campus.entity.SellerRating;
import com.example.campus.vo.AdminRatingVO;

/**
 * 管理端评价管理（SRS 22 / 33.2）。
 *
 * 口径：平台不删除评价，只把违规评价标记为 status=0，
 * 该状态会自动被信用聚合 SQL 排除（SRS 7、20：对违规评价由管理员审核处理）。
 */
public interface AdminRatingService extends IService<SellerRating> {

    /** 管理端评价列表，可按状态与评价内容筛选 */
    PageResult<AdminRatingVO> pageForAdmin(AdminRatingQueryRequest query);

    /** 标记违规 / 恢复评价：status 只接受 0 与 1 */
    void updateStatus(Long ratingId, Integer status);
}
