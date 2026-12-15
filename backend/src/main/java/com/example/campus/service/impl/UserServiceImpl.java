package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.campus.common.PageResult;
import com.example.campus.dto.AdminUserQueryRequest;
import com.example.campus.dto.LoginRequest;
import com.example.campus.dto.LoginResponse;
import com.example.campus.dto.PasswordUpdateRequest;
import com.example.campus.dto.ProfileUpdateRequest;
import com.example.campus.dto.RegisterRequest;
import com.example.campus.entity.User;
import com.example.campus.exception.BusinessException;
import com.example.campus.mapper.UserMapper;
import com.example.campus.security.JwtUtils;
import com.example.campus.security.LoginAttemptGuard;
import com.example.campus.service.UserService;
import com.example.campus.vo.AdminUserVO;
import com.example.campus.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final LoginAttemptGuard loginAttemptGuard;

    // 格式类校验（非空、长度、正则）已由 DTO 上的 @Valid 注解统一完成，此处只保留业务规则校验

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void register(RegisterRequest request) {
        if (this.getUserByUsername(request.getUsername()) != null) {
            throw new BusinessException("用户名已存在");
        }
        requirePhoneUnique(request.getPhone(), null);

        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setNickname(request.getNickname());
        user.setPhone(request.getPhone());
        user.setRole("USER");
        user.setStatus(1);
        user.setTokenVersion(0);

        this.save(user);
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        String username = request.getUsername();

        // 先看该账号是否处于爆破锁定期，锁定期间即使密码正确也不放行（SRS 27.2 / 计划书 17.7）
        long lockedMinutes = loginAttemptGuard.remainingLockMinutes(username);
        if (lockedMinutes > 0) {
            throw new BusinessException(429,
                    "登录失败次数过多，账号已临时锁定，请 " + lockedMinutes + " 分钟后再试");
        }

        User user = this.getUserByUsername(username);
        // 用户不存在与密码错误返回同一提示，避免账号枚举（SRS 6：登录失败不能返回过度详细的信息）
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            loginAttemptGuard.recordFailure(username);
            throw new BusinessException("用户名或密码错误");
        }

        if (!Integer.valueOf(1).equals(user.getStatus())) {
            throw new BusinessException("账号已被禁用");
        }

        // 只有真正登录成功才清零，避免"密码错几次后又蒙对"把计数抹掉
        loginAttemptGuard.clear(username);

        String token = jwtUtils.generateToken(user.getId(), user.getUsername(), user.getRole(),
                user.getTokenVersion());

        return new LoginResponse(
                token,
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                user.getRole(),
                user.getAvatar()
        );
    }

    @Override
    public UserVO getCurrentUser(Long userId) {
        return UserVO.from(this.getExistingUser(userId));
    }

    @Override
    public User getUserByUsername(String username) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getUsername, username);
        return this.getOne(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO updateProfile(Long userId, ProfileUpdateRequest request) {
        User user = this.getExistingUser(userId);
        requirePhoneUnique(request.getPhone(), userId);
        user.setNickname(request.getNickname());
        user.setAvatar(request.getAvatar());
        user.setPhone(request.getPhone());
        this.updateById(user);
        return UserVO.from(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePassword(Long userId, PasswordUpdateRequest request) {
        User user = this.getExistingUser(userId);
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BusinessException("原密码不正确");
        }
        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new BusinessException("新密码不能与原密码相同");
        }

        User update = new User();
        update.setId(userId);
        update.setPassword(passwordEncoder.encode(request.getNewPassword()));
        this.updateById(update);
        bumpTokenVersion(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void logout(Long userId) {
        bumpTokenVersion(userId);
    }

    /**
     * 自增令牌版本，使该账号已签发的全部 token 立即失效。
     * 用 SQL 原子自增而不是"查出来 +1 再写"，避免并发改密码/登出时互相覆盖。
     */
    private void bumpTokenVersion(Long userId) {
        this.update(new LambdaUpdateWrapper<User>()
                .eq(User::getId, userId)
                .setSql("token_version = token_version + 1"));
    }

    // ==================== 管理端（SRS 24 用户管理） ====================

    @Override
    public PageResult<AdminUserVO> pageForAdmin(AdminUserQueryRequest query) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            // 账号与昵称任一命中即可，用括号包住 or 条件避免与后续 eq 串味
            wrapper.and(w -> w.like(User::getUsername, keyword).or().like(User::getNickname, keyword));
        }
        wrapper.eq(StringUtils.hasText(query.getRole()), User::getRole, query.getRole())
                .eq(query.getStatus() != null, User::getStatus, query.getStatus())
                .orderByDesc(User::getCreatedAt)
                .orderByDesc(User::getId);

        Page<User> page = this.page(
                new Page<>(PageResult.normalizeCurrent(query.getCurrent()),
                        PageResult.normalizeSize(query.getSize())),
                wrapper);
        List<AdminUserVO> records = page.getRecords().stream().map(AdminUserVO::from).toList();
        return PageResult.of(page, records);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatusForAdmin(Long operatorId, Long userId, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException("状态值不合法");
        }
        User user = userId == null ? null : this.getById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        // 管理员把自己禁用会立刻失去后台权限，属于不可逆的自锁操作，直接拦下
        if (userId.equals(operatorId)) {
            throw new BusinessException("不能修改自己的账号状态");
        }
        if ("ADMIN".equals(user.getRole())) {
            throw new BusinessException("不能通过该接口修改管理员账号状态");
        }
        if (status.equals(user.getStatus())) {
            throw new BusinessException(status == 0 ? "该账号已是禁用状态" : "该账号已是启用状态");
        }

        // 条件更新：并发下重复点击只有一个能改成功，避免"禁用→启用"被后到的旧请求覆盖
        int rows = this.baseMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, userId)
                .eq(User::getStatus, user.getStatus())
                .set(User::getStatus, status));
        if (rows == 0) {
            throw new BusinessException("账号状态已变更，请刷新后重试");
        }
    }

    private User getExistingUser(Long userId) {
        User user = userId == null ? null : this.getById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        return user;
    }

    private void requirePhoneUnique(String phone, Long excludeUserId) {
        if (phone == null || phone.isEmpty()) {
            return;
        }
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getPhone, phone)
                .ne(excludeUserId != null, User::getId, excludeUserId);
        if (this.count(wrapper) > 0) {
            throw new BusinessException("该手机号已被其他用户使用");
        }
    }
}
