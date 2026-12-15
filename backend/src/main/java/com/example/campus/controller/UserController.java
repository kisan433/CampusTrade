package com.example.campus.controller;

import com.example.campus.common.Result;
import com.example.campus.dto.PasswordUpdateRequest;
import com.example.campus.dto.ProfileUpdateRequest;
import com.example.campus.security.SecurityUtils;
import com.example.campus.service.SellerRatingService;
import com.example.campus.service.UserService;
import com.example.campus.vo.SellerCreditVO;
import com.example.campus.vo.UserVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final SellerRatingService sellerRatingService;

    /** 用户信用聚合。as=SELLER（默认）为作为卖家的信用，as=BUYER 为作为买家的信用 */
    @GetMapping("/{id}/credit")
    public Result<SellerCreditVO> getCredit(@PathVariable Long id,
                                            @RequestParam(defaultValue = "SELLER") String as) {
        if ("BUYER".equalsIgnoreCase(as)) {
            return Result.success(sellerRatingService.getBuyerCredit(id));
        }
        return Result.success(sellerRatingService.getSellerCredit(id));
    }

    @PutMapping("/me")
    public Result<UserVO> updateProfile(@Valid @RequestBody ProfileUpdateRequest request) {
        return Result.success(userService.updateProfile(SecurityUtils.requireCurrentUserId(), request));
    }

    @PutMapping("/me/password")
    public Result<Void> updatePassword(@Valid @RequestBody PasswordUpdateRequest request) {
        userService.updatePassword(SecurityUtils.requireCurrentUserId(), request);
        return Result.success();
    }
}
