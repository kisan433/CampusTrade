package com.example.campus.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.campus.dto.CategorySaveRequest;
import com.example.campus.entity.Category;

import java.util.List;

public interface CategoryService extends IService<Category> {

    /** 启用状态的分类，按 sort 升序，供前台筛选使用 */
    List<Category> listEnabled();

    /** 全部分类含已禁用，供管理端使用 */
    List<Category> listAll();

    /** 取分类，不存在则抛业务异常 */
    Category getExisting(Long categoryId);

    /** 新增分类，返回主键（管理端，SRS 26） */
    Long createCategory(CategorySaveRequest request);

    /** 修改分类名称与排序（管理端） */
    void updateCategory(Long categoryId, CategorySaveRequest request);

    /** 启用/停用分类（管理端） */
    void updateStatus(Long categoryId, Integer status);

    /**
     * 删除分类。仅当没有任何商品引用该分类时允许，
     * 否则商品会指向不存在的分类，只能停用。
     */
    void deleteCategory(Long categoryId);
}
