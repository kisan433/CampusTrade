package com.example.campus.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.campus.common.PageResult;
import com.example.campus.dto.ProductAuditRequest;
import com.example.campus.dto.ProductQueryRequest;
import com.example.campus.dto.ProductSaveRequest;
import com.example.campus.entity.Product;
import com.example.campus.vo.AdminProductDetailVO;
import com.example.campus.vo.ProductDetailVO;
import com.example.campus.vo.ProductListVO;

import java.util.List;

public interface ProductService extends IService<Product> {

    /**
     * 公开商品列表，状态强制为 ON_SALE。
     * 不接受调用方指定 status，否则任何人都能查到他人待审核或被拒绝的商品。
     */
    PageResult<ProductListVO> pagePublicProducts(ProductQueryRequest query);

    /** 我的商品，卖家ID强制为当前用户，可按自己的任意状态筛选 */
    PageResult<ProductListVO> pageMyProducts(Long userId, ProductQueryRequest query);

    /** 管理端列表，可查任意状态（含待审核队列） */
    PageResult<ProductListVO> pageForAdmin(ProductQueryRequest query);

    /** 商品详情，含卖家信用与当前用户的收藏状态 */
    ProductDetailVO getDetail(Long productId, Long currentUserId);

    /**
     * 管理端商品详情（SRS 24）。在买家侧详情之上补齐卖家账号、分类/交易点状态、
     * 交易与举报记录，且不自增浏览量——审核属于平台内部行为，不应影响商品热度。
     */
    AdminProductDetailVO getAdminDetail(Long productId);

    Long createProduct(Long userId, ProductSaveRequest request);

    void updateProduct(Long userId, Long productId, ProductSaveRequest request);

    void deleteProduct(Long userId, Long productId);

    /** 卖家主动下架 */
    void offShelf(Long userId, Long productId);

    void increaseViewCount(Long productId);

    /** 管理员审核（SRS 24） */
    void audit(Long productId, ProductAuditRequest request);

    Product getExisting(Long productId);

    /** 批量把实体转成列表 VO，内部一次性加载关联数据避免 N+1 */
    List<ProductListVO> toListVOs(List<Product> products);
}
