package com.example.campus.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.campus.dto.LocationSaveRequest;
import com.example.campus.entity.CampusTradeLocation;

import java.util.List;

public interface CampusTradeLocationService extends IService<CampusTradeLocation> {

    /**
     * 启用状态的交易点，可按校区与区域过滤。
     * SRS 15：优先推荐公共区域，用户从预设点中选择。
     */
    List<CampusTradeLocation> listEnabled(String campus, String area);

    /** 去重后的校区列表，供前端级联选择第一级使用 */
    List<String> listCampuses();

    /** 取交易点，不存在或已停用则抛业务异常 */
    CampusTradeLocation getExisting(Long locationId);

    /** 全部交易点含已停用，供管理端使用 */
    List<CampusTradeLocation> listAll(String campus, String area);

    /** 新增交易点，返回主键（管理端） */
    Long createLocation(LocationSaveRequest request);

    /** 修改交易点信息（管理端） */
    void updateLocation(Long locationId, LocationSaveRequest request);

    /** 启用/停用交易点（管理端） */
    void updateStatus(Long locationId, Integer status);

    /** 删除交易点，被商品或交易记录引用时不允许删除 */
    void deleteLocation(Long locationId);
}
