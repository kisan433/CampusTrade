package com.example.campus.common;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.Data;

import java.util.List;

/**
 * 统一分页返回结构，全部列表接口共用，避免各模块各写一套。
 */
@Data
public class PageResult<T> {

    private static final long DEFAULT_PAGE_SIZE = 12L;
    private static final long MAX_PAGE_SIZE = 50L;

    private List<T> records;
    private long total;
    private long current;
    private long size;

    private PageResult(List<T> records, long total, long current, long size) {
        this.records = records;
        this.total = total;
        this.current = current;
        this.size = size;
    }

    public static <T> PageResult<T> of(IPage<T> page) {
        return new PageResult<>(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    /**
     * 用于「先分页查实体、再批量转换成 VO」的场景。
     * 列表转换前需要批量加载分类名、卖家昵称、封面图等关联数据以避免 N+1 查询，
     * 因此这里接收已转换好的记录列表，而不是逐个转换。
     */
    public static <T> PageResult<T> of(IPage<?> page, List<T> records) {
        return new PageResult<>(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    /** 页码归一化，null 与非法值回落到第 1 页 */
    public static long normalizeCurrent(Long current) {
        return current == null || current < 1 ? 1L : current;
    }

    /** 每页条数归一化，null 与非法值回落到默认值，并限制上限防止一次拖库 */
    public static long normalizeSize(Long size) {
        if (size == null || size < 1) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }
}
