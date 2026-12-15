package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.campus.dto.LocationSaveRequest;
import com.example.campus.entity.CampusTradeLocation;
import com.example.campus.entity.Product;
import com.example.campus.entity.TradeAppointment;
import com.example.campus.entity.TradeProposal;
import com.example.campus.exception.BusinessException;
import com.example.campus.mapper.CampusTradeLocationMapper;
import com.example.campus.mapper.ProductMapper;
import com.example.campus.mapper.TradeAppointmentMapper;
import com.example.campus.mapper.TradeProposalMapper;
import com.example.campus.service.CampusTradeLocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CampusTradeLocationServiceImpl
        extends ServiceImpl<CampusTradeLocationMapper, CampusTradeLocation>
        implements CampusTradeLocationService {

    private final ProductMapper productMapper;
    private final TradeProposalMapper tradeProposalMapper;
    private final TradeAppointmentMapper tradeAppointmentMapper;

    @Override
    public List<CampusTradeLocation> listEnabled(String campus, String area) {
        LambdaQueryWrapper<CampusTradeLocation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CampusTradeLocation::getStatus, 1)
                .eq(StringUtils.hasText(campus), CampusTradeLocation::getCampus, campus)
                .eq(StringUtils.hasText(area), CampusTradeLocation::getArea, area)
                .orderByAsc(CampusTradeLocation::getSort)
                .orderByAsc(CampusTradeLocation::getId);
        return this.list(wrapper);
    }

    @Override
    public List<String> listCampuses() {
        return this.listEnabled(null, null).stream()
                .map(CampusTradeLocation::getCampus)
                .distinct()
                .toList();
    }

    @Override
    public CampusTradeLocation getExisting(Long locationId) {
        CampusTradeLocation location = locationId == null ? null : this.getById(locationId);
        if (location == null) {
            throw new BusinessException("校园交易点不存在");
        }
        if (!Integer.valueOf(1).equals(location.getStatus())) {
            throw new BusinessException("该校园交易点已停用，请重新选择");
        }
        return location;
    }

    // ==================== 管理端（SRS 15 校园交易点管理） ====================

    @Override
    public List<CampusTradeLocation> listAll(String campus, String area) {
        LambdaQueryWrapper<CampusTradeLocation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StringUtils.hasText(campus), CampusTradeLocation::getCampus, campus)
                .eq(StringUtils.hasText(area), CampusTradeLocation::getArea, area)
                .orderByAsc(CampusTradeLocation::getCampus)
                .orderByAsc(CampusTradeLocation::getSort)
                .orderByAsc(CampusTradeLocation::getId);
        return this.list(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createLocation(LocationSaveRequest request) {
        CampusTradeLocation location = new CampusTradeLocation();
        applyRequest(location, request);
        // 新建交易点默认启用，管理员需要时再停用
        location.setStatus(1);
        this.save(location);
        return location.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateLocation(Long locationId, LocationSaveRequest request) {
        CampusTradeLocation existing = getLocationOrThrow(locationId);
        CampusTradeLocation update = new CampusTradeLocation();
        update.setId(existing.getId());
        applyRequest(update, request);
        this.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long locationId, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException("状态值不合法");
        }
        CampusTradeLocation existing = getLocationOrThrow(locationId);
        if (status.equals(existing.getStatus())) {
            throw new BusinessException(status == 0 ? "该交易点已停用" : "该交易点已启用");
        }

        CampusTradeLocation update = new CampusTradeLocation();
        update.setId(locationId);
        update.setStatus(status);
        this.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteLocation(Long locationId) {
        CampusTradeLocation existing = getLocationOrThrow(locationId);

        // 交易点一旦被商品或历史方案/预约引用，删除会让这些记录指向不存在的地点，
        // 因此只允许删除从未被使用的交易点，其余引导管理员改用停用
        requireUnused("商品", productMapper.selectCount(new LambdaQueryWrapper<Product>()
                .eq(Product::getCampusId, locationId)));
        requireUnused("交易方案", tradeProposalMapper.selectCount(new LambdaQueryWrapper<TradeProposal>()
                .eq(TradeProposal::getCampusLocationId, locationId)));
        requireUnused("交易预约", tradeAppointmentMapper.selectCount(new LambdaQueryWrapper<TradeAppointment>()
                .eq(TradeAppointment::getCampusLocationId, locationId)));

        this.removeById(existing.getId());
    }

    private void applyRequest(CampusTradeLocation location, LocationSaveRequest request) {
        location.setCampus(requireText(request.getCampus(), "请填写校区"));
        location.setArea(normalizeOptional(request.getArea()));
        location.setName(requireText(request.getName(), "请填写交易点名称"));
        location.setDescription(normalizeOptional(request.getDescription()));
        location.setSort(request.getSort() == null ? 0 : request.getSort());
    }

    /** 管理端编辑需要能操作已停用的交易点，因此不复用只认启用状态的 getExisting */
    private CampusTradeLocation getLocationOrThrow(Long locationId) {
        CampusTradeLocation location = locationId == null ? null : this.getById(locationId);
        if (location == null) {
            throw new BusinessException("校园交易点不存在");
        }
        return location;
    }

    private void requireUnused(String scene, Long count) {
        if (count != null && count > 0) {
            throw new BusinessException("该交易点已被 " + count + " 条" + scene + "引用，不能删除，可以改为停用");
        }
    }

    private String requireText(String value, String message) {
        String trimmed = value == null ? "" : value.trim();
        if (!StringUtils.hasText(trimmed)) {
            throw new BusinessException(message);
        }
        return trimmed;
    }

    private String normalizeOptional(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
