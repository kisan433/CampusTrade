package com.example.campus.controller;

import com.example.campus.common.PageResult;
import com.example.campus.common.Result;
import com.example.campus.dto.ProductQueryRequest;
import com.example.campus.dto.ProductSaveRequest;
import com.example.campus.security.SecurityUtils;
import com.example.campus.service.ProductService;
import com.example.campus.vo.ProductDetailVO;
import com.example.campus.vo.ProductListVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    /** 公开列表，游客可访问，只返回在售商品 */
    @GetMapping
    public Result<PageResult<ProductListVO>> list(@ModelAttribute ProductQueryRequest query) {
        return Result.success(productService.pagePublicProducts(query));
    }

    /** 我的商品，需要登录。必须声明在 /{id} 之前以免被路径变量吞掉 */
    @GetMapping("/mine")
    public Result<PageResult<ProductListVO>> mine(@ModelAttribute ProductQueryRequest query) {
        return Result.success(productService.pageMyProducts(SecurityUtils.requireCurrentUserId(), query));
    }

    /**
     * 商品详情，游客可访问。浏览量在 Service 层按需自增，
     * 卖家自己查看不会虚增计数。
     */
    @GetMapping("/{id}")
    public Result<ProductDetailVO> detail(@PathVariable Long id) {
        return Result.success(productService.getDetail(id, SecurityUtils.getCurrentUserId()));
    }

    @PostMapping
    public Result<Long> create(@Valid @RequestBody ProductSaveRequest request) {
        return Result.success(productService.createProduct(SecurityUtils.requireCurrentUserId(), request));
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody ProductSaveRequest request) {
        productService.updateProduct(SecurityUtils.requireCurrentUserId(), id, request);
        return Result.success();
    }

    @PutMapping("/{id}/off-shelf")
    public Result<Void> offShelf(@PathVariable Long id) {
        productService.offShelf(SecurityUtils.requireCurrentUserId(), id);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        productService.deleteProduct(SecurityUtils.requireCurrentUserId(), id);
        return Result.success();
    }
}
