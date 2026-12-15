package com.example.campus.controller.admin;

import com.example.campus.common.Result;
import com.example.campus.dto.LocationSaveRequest;
import com.example.campus.dto.StatusUpdateRequest;
import com.example.campus.entity.CampusTradeLocation;
import com.example.campus.service.CampusTradeLocationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理员校园交易点管理（SRS 15）。
 * 有下架某个交易点的诉求时优先使用停用：历史方案与预约里还留着它的名字，
 * 停用只影响新的选择，删除会让老记录失去指向。
 */
@RestController
@RequestMapping("/api/admin/locations")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminLocationController {

    private final CampusTradeLocationService locationService;

    /** 含已停用交易点，可按校区与区域过滤 */
    @GetMapping
    public Result<List<CampusTradeLocation>> list(@RequestParam(required = false) String campus,
                                                  @RequestParam(required = false) String area) {
        return Result.success(locationService.listAll(campus, area));
    }

    @PostMapping
    public Result<Long> create(@Valid @RequestBody LocationSaveRequest request) {
        return Result.success(locationService.createLocation(request));
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody LocationSaveRequest request) {
        locationService.updateLocation(id, request);
        return Result.success();
    }

    @PostMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id,
                                     @Valid @RequestBody StatusUpdateRequest request) {
        locationService.updateStatus(id, request.getStatus());
        return Result.success();
    }

    /** 仅允许删除从未被商品、方案或预约引用的交易点 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        locationService.deleteLocation(id);
        return Result.success();
    }
}
