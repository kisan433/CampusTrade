package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.campus.common.PageResult;
import com.example.campus.dto.AdminRatingQueryRequest;
import com.example.campus.entity.SellerRating;
import com.example.campus.entity.Trade;
import com.example.campus.entity.User;
import com.example.campus.exception.BusinessException;
import com.example.campus.mapper.SellerRatingMapper;
import com.example.campus.mapper.TradeMapper;
import com.example.campus.mapper.UserMapper;
import com.example.campus.service.AdminRatingService;
import com.example.campus.vo.AdminRatingVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminRatingServiceImpl extends ServiceImpl<SellerRatingMapper, SellerRating>
        implements AdminRatingService {

    private static final String RATER_ROLE_BUYER = "BUYER";

    private final UserMapper userMapper;
    private final TradeMapper tradeMapper;

    @Override
    public PageResult<AdminRatingVO> pageForAdmin(AdminRatingQueryRequest query) {
        LambdaQueryWrapper<SellerRating> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(query.getStatus() != null, SellerRating::getStatus, query.getStatus())
                .like(StringUtils.hasText(query.getKeyword()), SellerRating::getContent, query.getKeyword())
                .orderByDesc(SellerRating::getCreatedAt)
                .orderByDesc(SellerRating::getId);

        Page<SellerRating> page = this.page(
                new Page<>(PageResult.normalizeCurrent(query.getCurrent()),
                        PageResult.normalizeSize(query.getSize())),
                wrapper);
        return PageResult.of(page, toVOs(page.getRecords()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long ratingId, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException("状态取值不合法");
        }
        SellerRating rating = ratingId == null ? null : this.getById(ratingId);
        if (rating == null) {
            throw new BusinessException("评价不存在");
        }
        if (status.equals(rating.getStatus())) {
            throw new BusinessException(status == 0 ? "该评价已被标记违规" : "该评价当前就是正常状态");
        }

        // 条件更新：两个管理员同时处理同一条评价时只有一个能落库
        int rows = this.baseMapper.update(null, new LambdaUpdateWrapper<SellerRating>()
                .eq(SellerRating::getId, ratingId)
                .eq(SellerRating::getStatus, rating.getStatus())
                .set(SellerRating::getStatus, status));
        if (rows == 0) {
            throw new BusinessException("评价状态已变更，请刷新后重试");
        }
    }

    /** 批量补齐买卖双方昵称与交易单号，避免逐行查询 */
    private List<AdminRatingVO> toVOs(List<SellerRating> ratings) {
        if (ratings == null || ratings.isEmpty()) {
            return List.of();
        }

        Set<Long> userIds = new HashSet<>();
        Set<Long> tradeIds = new HashSet<>();
        for (SellerRating rating : ratings) {
            if (rating.getSellerId() != null) {
                userIds.add(rating.getSellerId());
            }
            if (rating.getBuyerId() != null) {
                userIds.add(rating.getBuyerId());
            }
            if (rating.getTradeId() != null) {
                tradeIds.add(rating.getTradeId());
            }
        }

        Map<Long, User> users = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                        .collect(Collectors.toMap(User::getId, Function.identity()));
        Map<Long, Trade> trades = tradeIds.isEmpty() ? Map.of()
                : tradeMapper.selectBatchIds(tradeIds).stream()
                        .collect(Collectors.toMap(Trade::getId, Function.identity()));

        return ratings.stream().map(rating -> {
            AdminRatingVO vo = new AdminRatingVO();
            vo.setId(rating.getId());
            vo.setTradeId(rating.getTradeId());
            Trade trade = rating.getTradeId() == null ? null : trades.get(rating.getTradeId());
            vo.setTradeNo(trade == null ? null : trade.getTradeNo());
            vo.setRaterRole(rating.getRaterRole());
            vo.setSellerId(rating.getSellerId());
            vo.setBuyerId(rating.getBuyerId());
            vo.setOverallScore(rating.getOverallScore());
            vo.setDescriptionScore(rating.getDescriptionScore());
            vo.setCommunicationScore(rating.getCommunicationScore());
            vo.setPunctualityScore(rating.getPunctualityScore());
            vo.setContent(rating.getContent());
            vo.setStatus(rating.getStatus());
            vo.setCreatedAt(rating.getCreatedAt());

            // 买家评卖家时评价人是买家，被评价人是卖家；卖家评买家时相反
            boolean byBuyer = RATER_ROLE_BUYER.equals(rating.getRaterRole());
            vo.setRaterNickname(nicknameOf(users, byBuyer ? rating.getBuyerId() : rating.getSellerId()));
            vo.setTargetNickname(nicknameOf(users, byBuyer ? rating.getSellerId() : rating.getBuyerId()));
            return vo;
        }).toList();
    }

    private String nicknameOf(Map<Long, User> users, Long userId) {
        User user = userId == null ? null : users.get(userId);
        return user == null ? null : user.getNickname();
    }
}
