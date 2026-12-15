package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.campus.common.PageResult;
import com.example.campus.dto.RatingCreateRequest;
import com.example.campus.entity.SellerRating;
import com.example.campus.entity.Trade;
import com.example.campus.entity.User;
import com.example.campus.enums.TradeStatus;
import com.example.campus.exception.BusinessException;
import com.example.campus.mapper.SellerRatingMapper;
import com.example.campus.mapper.TradeMapper;
import com.example.campus.mapper.UserMapper;
import com.example.campus.service.SellerRatingService;
import com.example.campus.vo.RatingVO;
import com.example.campus.vo.SellerCreditVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SellerRatingServiceImpl extends ServiceImpl<SellerRatingMapper, SellerRating>
        implements SellerRatingService {

    private static final String ROLE_BUYER = "BUYER";
    private static final String ROLE_SELLER = "SELLER";

    private final TradeMapper tradeMapper;
    private final UserMapper userMapper;

    @Override
    public SellerCreditVO getSellerCredit(Long sellerId) {
        SellerCreditVO credit = this.baseMapper.selectSellerCredit(sellerId);
        if (credit == null) {
            // 理论上聚合查询总会返回一行，此处仅作为防御
            credit = new SellerCreditVO();
            credit.setAvgScore(BigDecimal.ZERO);
            credit.setGoodRate(BigDecimal.ZERO);
            credit.setRatingCount(0);
        }
        credit.setSellerId(sellerId);

        User seller = userMapper.selectById(sellerId);
        if (seller != null) {
            credit.setNickname(seller.getNickname());
            credit.setAvatar(seller.getAvatar());
        }

        // 完成交易数来自 trade 表，不能混进评价表的聚合查询
        LambdaQueryWrapper<Trade> tradeWrapper = new LambdaQueryWrapper<>();
        tradeWrapper.eq(Trade::getSellerId, sellerId)
                .eq(Trade::getStatus, TradeStatus.COMPLETED.name());
        credit.setCompletedTrades(Math.toIntExact(tradeMapper.selectCount(tradeWrapper)));

        return credit;
    }

    @Override
    public SellerCreditVO getBuyerCredit(Long buyerId) {
        SellerCreditVO credit = this.baseMapper.selectBuyerCredit(buyerId);
        if (credit == null) {
            credit = new SellerCreditVO();
            credit.setAvgScore(BigDecimal.ZERO);
            credit.setGoodRate(BigDecimal.ZERO);
            credit.setRatingCount(0);
        }
        credit.setSellerId(buyerId);

        User buyer = userMapper.selectById(buyerId);
        if (buyer != null) {
            credit.setNickname(buyer.getNickname());
            credit.setAvatar(buyer.getAvatar());
        }

        LambdaQueryWrapper<Trade> tradeWrapper = new LambdaQueryWrapper<>();
        tradeWrapper.eq(Trade::getBuyerId, buyerId)
                .eq(Trade::getStatus, TradeStatus.COMPLETED.name());
        credit.setCompletedTrades(Math.toIntExact(tradeMapper.selectCount(tradeWrapper)));

        return credit;
    }

    @Override
    public PageResult<RatingVO> pageSellerRatings(Long sellerId, long current, long size) {
        LambdaQueryWrapper<SellerRating> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SellerRating::getSellerId, sellerId)
                .eq(SellerRating::getRaterRole, ROLE_BUYER)
                .eq(SellerRating::getStatus, 1)
                .orderByDesc(SellerRating::getCreatedAt)
                .orderByDesc(SellerRating::getId);
        Page<SellerRating> page = this.page(
                new Page<>(PageResult.normalizeCurrent(current), PageResult.normalizeSize(size)),
                wrapper);
        if (page.getRecords().isEmpty()) {
            return PageResult.of(page, List.of());
        }

        Set<Long> buyerIds = page.getRecords().stream().map(SellerRating::getBuyerId).collect(Collectors.toSet());
        Map<Long, User> buyers = buyerIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(buyerIds).stream()
                        .collect(Collectors.toMap(User::getId, Function.identity()));

        List<RatingVO> vos = page.getRecords().stream().map(rating -> {
            RatingVO vo = toVO(rating);
            User buyer = buyers.get(rating.getBuyerId());
            if (buyer != null) {
                vo.setBuyerNickname(buyer.getNickname());
                vo.setBuyerAvatar(buyer.getAvatar());
            }
            return vo;
        }).toList();

        return PageResult.of(page, vos);
    }

    @Override
    public PageResult<RatingVO> pageBuyerRatings(Long buyerId, long current, long size) {
        LambdaQueryWrapper<SellerRating> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SellerRating::getBuyerId, buyerId)
                .eq(SellerRating::getRaterRole, ROLE_SELLER)
                .eq(SellerRating::getStatus, 1)
                .orderByDesc(SellerRating::getCreatedAt)
                .orderByDesc(SellerRating::getId);
        Page<SellerRating> page = this.page(
                new Page<>(PageResult.normalizeCurrent(current), PageResult.normalizeSize(size)),
                wrapper);
        if (page.getRecords().isEmpty()) {
            return PageResult.of(page, List.of());
        }

        Set<Long> sellerIds = page.getRecords().stream().map(SellerRating::getSellerId).collect(Collectors.toSet());
        Map<Long, User> sellers = sellerIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(sellerIds).stream()
                        .collect(Collectors.toMap(User::getId, Function.identity()));

        List<RatingVO> vos = page.getRecords().stream().map(rating -> {
            RatingVO vo = toVO(rating);
            User seller = sellers.get(rating.getSellerId());
            if (seller != null) {
                vo.setSellerNickname(seller.getNickname());
                vo.setSellerAvatar(seller.getAvatar());
            }
            return vo;
        }).toList();

        return PageResult.of(page, vos);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRating(Long userId, Long tradeId, RatingCreateRequest request) {
        Trade trade = tradeMapper.selectById(tradeId);
        if (trade == null) {
            throw new BusinessException("交易不存在");
        }
        // 互评：买家评卖家、卖家评买家，其余人无权评价（计划书 7.4）
        String raterRole;
        if (trade.getBuyerId().equals(userId)) {
            raterRole = ROLE_BUYER;
        } else if (trade.getSellerId().equals(userId)) {
            raterRole = ROLE_SELLER;
        } else {
            throw new BusinessException("只有该交易的买卖双方可以评价");
        }
        if (!TradeStatus.COMPLETED.name().equals(trade.getStatus())) {
            throw new BusinessException("交易完成后才能评价");
        }
        if (this.hasRated(tradeId, raterRole)) {
            throw new BusinessException("您已评价过该交易，不能重复评价");
        }
        if (ROLE_BUYER.equals(raterRole) && request.getDescriptionScore() == null) {
            throw new BusinessException("请评价商品描述真实性");
        }

        SellerRating rating = new SellerRating();
        rating.setTradeId(tradeId);
        rating.setSellerId(trade.getSellerId());
        rating.setBuyerId(trade.getBuyerId());
        rating.setRaterRole(raterRole);
        rating.setOverallScore(request.getOverallScore());
        rating.setDescriptionScore(request.getDescriptionScore());
        rating.setCommunicationScore(request.getCommunicationScore());
        rating.setPunctualityScore(request.getPunctualityScore());
        rating.setContent(request.getContent());
        rating.setStatus(1);

        // 并发下两次重复提交可能都通过上面的 hasRated 检查，
        // 此时 uk_trade_rater 唯一约束会拦下后到的那条并转为友好提示。
        this.save(rating);
        return rating.getId();
    }

    @Override
    public boolean hasRated(Long tradeId, String raterRole) {
        LambdaQueryWrapper<SellerRating> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SellerRating::getTradeId, tradeId)
                .eq(SellerRating::getRaterRole, raterRole);
        return this.count(wrapper) > 0;
    }

    @Override
    public RatingVO getRatingByTrade(Long tradeId) {
        LambdaQueryWrapper<SellerRating> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SellerRating::getTradeId, tradeId)
                .eq(SellerRating::getRaterRole, ROLE_BUYER)
                .last("LIMIT 1");
        SellerRating rating = this.getOne(wrapper);
        return rating == null ? null : toVO(rating);
    }

    private RatingVO toVO(SellerRating rating) {
        RatingVO vo = new RatingVO();
        vo.setId(rating.getId());
        vo.setTradeId(rating.getTradeId());
        vo.setSellerId(rating.getSellerId());
        vo.setBuyerId(rating.getBuyerId());
        vo.setRaterRole(rating.getRaterRole());
        vo.setOverallScore(rating.getOverallScore());
        vo.setDescriptionScore(rating.getDescriptionScore());
        vo.setCommunicationScore(rating.getCommunicationScore());
        vo.setPunctualityScore(rating.getPunctualityScore());
        vo.setContent(rating.getContent());
        vo.setCreatedAt(rating.getCreatedAt());
        return vo;
    }
}
