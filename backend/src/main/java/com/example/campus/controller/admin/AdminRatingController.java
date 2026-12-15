package com.example.campus.controller.admin;

import com.example.campus.common.PageResult;
import com.example.campus.common.Result;
import com.example.campus.dto.AdminRatingQueryRequest;
import com.example.campus.dto.StatusUpdateRequest;
import com.example.campus.service.AdminRatingService;
import com.example.campus.vo.AdminRatingVO;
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
 * 管理员评价管理（SRS 22 / 33.2）。
 *
 * 只提供查询与"标记违规 / 恢复"：平台不删除评价，
 * 违规评价的状态变更会自动被信用聚合排除（SRS 7）。
 */
@RestController
@RequestMapping("/api/admin/ratings")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminRatingController {

    private final AdminRatingService adminRatingService;

    @GetMapping
    public Result<PageResult<AdminRatingVO>> list(@ModelAttribute AdminRatingQueryRequest query) {
        return Result.success(adminRatingService.pageForAdmin(query));
    }

    /** status=0 标记违规（不计入卖家信用），status=1 恢复 */
    @PostMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id,
                                     @Valid @RequestBody StatusUpdateRequest request) {
        adminRatingService.updateStatus(id, request.getStatus());
        return Result.success();
    }
}
