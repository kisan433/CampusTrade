package com.example.campus.controller;

import com.example.campus.common.Result;
import com.example.campus.entity.Category;
import com.example.campus.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 分类是纯参考数据，没有任何敏感字段，直接返回实体而不再包一层 VO。
 * 分类的增删改见 AdminCategoryController，此处只提供前台查询。
 */
@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public Result<List<Category>> list() {
        return Result.success(categoryService.listEnabled());
    }
}
