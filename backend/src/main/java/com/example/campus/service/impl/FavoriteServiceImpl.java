package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.campus.common.PageResult;
import com.example.campus.entity.Favorite;
import com.example.campus.entity.Product;
import com.example.campus.exception.BusinessException;
import com.example.campus.mapper.FavoriteMapper;
import com.example.campus.mapper.ProductMapper;
import com.example.campus.service.FavoriteService;
import com.example.campus.service.ProductService;
import com.example.campus.vo.ProductListVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FavoriteServiceImpl extends ServiceImpl<FavoriteMapper, Favorite> implements FavoriteService {

    private final ProductMapper productMapper;
    private final ProductService productService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void add(Long userId, Long productId) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BusinessException("商品不存在");
        }
        if (userId.equals(product.getUserId())) {
            throw new BusinessException("不能收藏自己发布的商品");
        }
        if (this.isFavorited(userId, productId)) {
            throw new BusinessException("已经收藏过该商品");
        }

        Favorite favorite = new Favorite();
        favorite.setUserId(userId);
        favorite.setProductId(productId);
        // 并发双击可能同时通过上面的 isFavorited 检查，
        // 此时 uk_user_product 会拦下后到的那条（SRS 19）
        this.save(favorite);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long userId, Long productId) {
        LambdaQueryWrapper<Favorite> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Favorite::getUserId, userId).eq(Favorite::getProductId, productId);
        this.remove(wrapper);
    }

    @Override
    public PageResult<ProductListVO> pageMyFavorites(Long userId, long current, long size) {
        LambdaQueryWrapper<Favorite> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Favorite::getUserId, userId)
                .orderByDesc(Favorite::getCreatedAt)
                .orderByDesc(Favorite::getId);
        Page<Favorite> page = this.page(
                new Page<>(PageResult.normalizeCurrent(current), PageResult.normalizeSize(size)),
                wrapper);

        List<Long> productIds = page.getRecords().stream().map(Favorite::getProductId).toList();
        if (productIds.isEmpty()) {
            return PageResult.of(page, List.of());
        }

        // selectBatchIds 不保证返回顺序，这里按收藏时间重新排序；
        // 已被删除的商品查不到，直接跳过而不是留下空洞
        Map<Long, Product> productById = productMapper.selectBatchIds(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        List<Product> ordered = productIds.stream()
                .map(productById::get)
                .filter(Objects::nonNull)
                .toList();

        return PageResult.of(page, productService.toListVOs(ordered));
    }

    @Override
    public boolean isFavorited(Long userId, Long productId) {
        if (userId == null || productId == null) {
            return false;
        }
        LambdaQueryWrapper<Favorite> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Favorite::getUserId, userId).eq(Favorite::getProductId, productId);
        return this.count(wrapper) > 0;
    }
}
