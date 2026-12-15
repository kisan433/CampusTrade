package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.campus.dto.CategorySaveRequest;
import com.example.campus.entity.Category;
import com.example.campus.entity.Product;
import com.example.campus.exception.BusinessException;
import com.example.campus.mapper.CategoryMapper;
import com.example.campus.mapper.ProductMapper;
import com.example.campus.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl extends ServiceImpl<CategoryMapper, Category> implements CategoryService {

    private final ProductMapper productMapper;

    @Override
    public List<Category> listEnabled() {
        LambdaQueryWrapper<Category> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Category::getStatus, 1)
                .orderByAsc(Category::getSort)
                .orderByAsc(Category::getId);
        return this.list(wrapper);
    }

    @Override
    public List<Category> listAll() {
        LambdaQueryWrapper<Category> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(Category::getSort).orderByAsc(Category::getId);
        return this.list(wrapper);
    }

    @Override
    public Category getExisting(Long categoryId) {
        Category category = categoryId == null ? null : this.getById(categoryId);
        if (category == null) {
            throw new BusinessException("商品分类不存在");
        }
        return category;
    }

    // ==================== 管理端（SRS 26 分类管理） ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createCategory(CategorySaveRequest request) {
        String name = normalizeName(request.getName());
        requireNameUnique(name, null);

        Category category = new Category();
        category.setName(name);
        category.setSort(request.getSort() == null ? 0 : request.getSort());
        // 新建分类默认启用，管理员需要时再停用
        category.setStatus(1);
        this.save(category);
        return category.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCategory(Long categoryId, CategorySaveRequest request) {
        Category existing = getExisting(categoryId);
        String name = normalizeName(request.getName());
        requireNameUnique(name, categoryId);

        Category update = new Category();
        update.setId(existing.getId());
        update.setName(name);
        update.setSort(request.getSort() == null ? existing.getSort() : request.getSort());
        this.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long categoryId, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException("状态值不合法");
        }
        Category existing = getExisting(categoryId);
        if (status.equals(existing.getStatus())) {
            throw new BusinessException(status == 0 ? "该分类已停用" : "该分类已启用");
        }

        Category update = new Category();
        update.setId(categoryId);
        update.setStatus(status);
        this.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long categoryId) {
        Category existing = getExisting(categoryId);

        // 分类被商品引用后不能删除，否则商品详情会查不到分类名（SRS 26）
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Product::getCategoryId, categoryId);
        long used = productMapper.selectCount(wrapper);
        if (used > 0) {
            throw new BusinessException("该分类下还有 " + used + " 件商品，不能删除，可以改为停用");
        }

        this.removeById(existing.getId());
    }

    private String normalizeName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (!StringUtils.hasText(trimmed)) {
            throw new BusinessException("请填写分类名称");
        }
        return trimmed;
    }

    /**
     * 分类名唯一。数据库 uk_name 是最后一道防线，
     * 这里先查一次是为了给出"分类名已存在"而不是笼统的"数据已存在"。
     */
    private void requireNameUnique(String name, Long excludeId) {
        LambdaQueryWrapper<Category> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Category::getName, name)
                .ne(excludeId != null, Category::getId, excludeId);
        if (this.count(wrapper) > 0) {
            throw new BusinessException("分类名称已存在");
        }
    }
}
