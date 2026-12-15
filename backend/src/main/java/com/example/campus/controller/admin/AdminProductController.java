package com.example.campus.controller.admin;

import com.example.campus.common.PageResult;
import com.example.campus.common.Result;
import com.example.campus.dto.ProductAuditRequest;
import com.example.campus.dto.ProductQueryRequest;
import com.example.campus.service.ProductService;
import com.example.campus.vo.AdminProductDetailVO;
import com.example.campus.vo.ProductListVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员商品审核台（SRS 24）。
 * SecurityConfig 已对 /api/admin/** 做了角色拦截，这里的 @PreAuthorize 是第二道防线：
 * 万一将来新增了不匹配该前缀的管理接口，注解仍然生效。
 */
@RestController
@RequestMapping("/api/admin/products")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminProductController {

    private final ProductService productService;

    /** 管理端列表，可传 status=PENDING 取待审核队列 */
    @GetMapping
    public Result<PageResult<ProductListVO>> list(@ModelAttribute ProductQueryRequest query) {
        return Result.success(productService.pageForAdmin(query));
    }

    @GetMapping("/{id}")
    public Result<AdminProductDetailVO> detail(@PathVariable Long id) {
        return Result.success(productService.getAdminDetail(id));
    }

    @PostMapping("/{id}/audit")
    public Result<Void> audit(@PathVariable Long id, @Valid @RequestBody ProductAuditRequest request) {
        productService.audit(id, request);
        return Result.success();
    }
}
