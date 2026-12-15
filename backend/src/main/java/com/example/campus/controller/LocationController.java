package com.example.campus.controller;

import com.example.campus.common.Result;
import com.example.campus.entity.CampusTradeLocation;
import com.example.campus.service.CampusTradeLocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 校园公共交易点（SRS 15）。前端用「校区 → 区域 → 交易点」三级级联选择，
 * 因此额外提供去重后的校区列表。
 */
@RestController
@RequestMapping("/api/locations")
@RequiredArgsConstructor
public class LocationController {

    private final CampusTradeLocationService locationService;

    @GetMapping
    public Result<List<CampusTradeLocation>> list(@RequestParam(required = false) String campus,
                                                  @RequestParam(required = false) String area) {
        return Result.success(locationService.listEnabled(campus, area));
    }

    @GetMapping("/campuses")
    public Result<List<String>> campuses() {
        return Result.success(locationService.listCampuses());
    }
}
