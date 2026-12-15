package com.example.campus.controller.admin;

import com.example.campus.common.PageResult;
import com.example.campus.common.Result;
import com.example.campus.dto.AdminUserQueryRequest;
import com.example.campus.dto.StatusUpdateRequest;
import com.example.campus.security.SecurityUtils;
import com.example.campus.service.UserService;
import com.example.campus.vo.AdminUserVO;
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
 * 管理员用户管理（SRS 24）。
 * 只提供查询与启用/禁用：用户资料、密码属于用户自己的账号权利，
 * 管理员代改会破坏"操作留痕对应到本人"的前提。
 */
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminUserController {

    private final UserService userService;

    @GetMapping
    public Result<PageResult<AdminUserVO>> list(@ModelAttribute AdminUserQueryRequest query) {
        return Result.success(userService.pageForAdmin(query));
    }

    /** 禁用违规账号 / 恢复误禁账号 */
    @PostMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id,
                                     @Valid @RequestBody StatusUpdateRequest request) {
        userService.updateStatusForAdmin(SecurityUtils.requireCurrentUserId(), id, request.getStatus());
        return Result.success();
    }
}
