package com.example.campus.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.campus.common.PageResult;
import com.example.campus.entity.Favorite;
import com.example.campus.vo.ProductListVO;

public interface FavoriteService extends IService<Favorite> {

    void add(Long userId, Long productId);

    void remove(Long userId, Long productId);

    /** 我的收藏，按收藏时间倒序 */
    PageResult<ProductListVO> pageMyFavorites(Long userId, long current, long size);

    boolean isFavorited(Long userId, Long productId);
}
