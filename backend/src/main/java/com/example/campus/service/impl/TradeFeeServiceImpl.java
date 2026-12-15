package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.campus.common.PageResult;
import com.example.campus.entity.Trade;
import com.example.campus.entity.TradeFee;
import com.example.campus.entity.User;
import com.example.campus.enums.FeeStatus;
import com.example.campus.enums.PaymentChannel;
import com.example.campus.exception.BusinessException;
import com.example.campus.mapper.TradeFeeMapper;
import com.example.campus.mapper.TradeMapper;
import com.example.campus.mapper.UserMapper;
import com.example.campus.service.TradeFeeService;
import com.example.campus.vo.TradeFeeVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 平台服务费台账。
 * 计费基数取成交价快照（不可篡改）。平台对每笔成交提供账号信息中转与担保协助，
 * 因此按同一口径计费，不再有免收情形。
 */
@Service
@RequiredArgsConstructor
public class TradeFeeServiceImpl extends ServiceImpl<TradeFeeMapper, TradeFee> implements TradeFeeService {

    private static final BigDecimal MIN_FEE = new BigDecimal("0.5");
    private static final BigDecimal MAX_FEE = new BigDecimal("20");

    /** 费率可通过配置调整，默认 1% */
    @Value("${platform.fee.rate:0.01}")
    private BigDecimal rate;

    private final TradeMapper tradeMapper;
    private final UserMapper userMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TradeFee generateForTrade(Trade trade, BigDecimal confirmedAmount, String payChannel) {
        if (trade == null || trade.getId() == null) {
            throw new BusinessException("交易不存在，无法生成服务费");
        }
        // 幂等：同一交易只生成一条（uk_trade 是数据库层兜底）
        TradeFee existing = this.getOne(new LambdaQueryWrapper<TradeFee>()
                .eq(TradeFee::getTradeId, trade.getId()), false);
        if (existing != null) {
            return existing;
        }

        BigDecimal base = trade.getFinalPrice() != null ? trade.getFinalPrice() : confirmedAmount;
        if (base == null) {
            base = BigDecimal.ZERO;
        }

        TradeFee fee = new TradeFee();
        fee.setTradeId(trade.getId());
        fee.setSellerId(trade.getSellerId());
        fee.setBaseAmount(base.setScale(2, RoundingMode.HALF_UP));
        fee.setRate(rate);
        fee.setPayChannel(payChannel);
        fee.setFeeAmount(calcFee(base));
        fee.setStatus(FeeStatus.PENDING.name());
        this.save(fee);
        return fee;
    }

    @Override
    public BigDecimal estimate(BigDecimal baseAmount) {
        return calcFee(baseAmount);
    }

    @Override
    public String ruleText() {
        BigDecimal percent = rate.multiply(BigDecimal.valueOf(100)).stripTrailingZeros();
        return "平台服务费＝成交价 × " + percent.toPlainString() + "%，最低 " + MIN_FEE.stripTrailingZeros().toPlainString()
                + " 元、最高 " + MAX_FEE.stripTrailingZeros().toPlainString() + " 元";
    }

    @Override
    public PageResult<TradeFeeVO> pageForAdmin(String status, long current, long size) {
        LambdaQueryWrapper<TradeFee> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StringUtils.hasText(status), TradeFee::getStatus, status)
                .orderByDesc(TradeFee::getCreatedAt)
                .orderByDesc(TradeFee::getId);

        Page<TradeFee> page = this.page(
                new Page<>(PageResult.normalizeCurrent(current), PageResult.normalizeSize(size)),
                wrapper);
        List<TradeFee> records = page.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(page, List.of());
        }

        Set<Long> tradeIds = records.stream().map(TradeFee::getTradeId).collect(Collectors.toSet());
        Set<Long> sellerIds = records.stream().map(TradeFee::getSellerId).collect(Collectors.toSet());
        Map<Long, Trade> trades = tradeMapper.selectBatchIds(tradeIds).stream()
                .collect(Collectors.toMap(Trade::getId, Function.identity()));
        Map<Long, User> sellers = userMapper.selectBatchIds(sellerIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        List<TradeFeeVO> vos = records.stream().map(fee -> {
            TradeFeeVO vo = new TradeFeeVO();
            vo.setId(fee.getId());
            vo.setTradeId(fee.getTradeId());
            Trade trade = trades.get(fee.getTradeId());
            vo.setTradeNo(trade != null ? trade.getTradeNo() : null);
            vo.setSellerId(fee.getSellerId());
            User seller = sellers.get(fee.getSellerId());
            vo.setSellerNickname(seller != null ? seller.getNickname() : null);
            vo.setBaseAmount(fee.getBaseAmount());
            vo.setRate(fee.getRate());
            vo.setFeeAmount(fee.getFeeAmount());
            vo.setPayChannel(fee.getPayChannel());
            vo.setStatus(fee.getStatus());
            vo.setCreatedAt(fee.getCreatedAt());
            vo.setSettledAt(fee.getSettledAt());
            return vo;
        }).toList();
        return PageResult.of(page, vos);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void settle(Long feeId) {
        TradeFee fee = feeId == null ? null : this.getById(feeId);
        if (fee == null) {
            throw new BusinessException("服务费记录不存在");
        }
        if (FeeStatus.SETTLED.name().equals(fee.getStatus())) {
            throw new BusinessException("该笔服务费已结算");
        }
        if (FeeStatus.WAIVED.name().equals(fee.getStatus())) {
            throw new BusinessException("该笔服务费已免收，无需结算");
        }
        int rows = this.baseMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<TradeFee>()
                .eq(TradeFee::getId, feeId)
                .eq(TradeFee::getStatus, FeeStatus.PENDING.name())
                .set(TradeFee::getStatus, FeeStatus.SETTLED.name())
                .set(TradeFee::getSettledAt, LocalDateTime.now()));
        if (rows == 0) {
            throw new BusinessException("服务费状态已变更，请刷新后重试");
        }
    }

    @Override
    public BigDecimal settledTotal() {
        return sumByStatus(FeeStatus.SETTLED);
    }

    @Override
    public BigDecimal pendingTotal() {
        return sumByStatus(FeeStatus.PENDING);
    }

    /** 金额合计交给数据库算，避免把整表捞进内存 */
    private BigDecimal sumByStatus(FeeStatus status) {
        QueryWrapper<TradeFee> wrapper = new QueryWrapper<>();
        wrapper.select("IFNULL(SUM(fee_amount), 0) AS total")
                .eq("status", status.name());
        List<Map<String, Object>> rows = this.baseMapper.selectMaps(wrapper);
        if (rows == null || rows.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        for (Map.Entry<String, Object> entry : rows.get(0).entrySet()) {
            if (entry.getKey().equalsIgnoreCase("total") && entry.getValue() instanceof Number number) {
                return BigDecimal.valueOf(number.doubleValue()).setScale(2, RoundingMode.HALF_UP);
            }
        }
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal calcFee(BigDecimal base) {
        if (base == null || base.signum() <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal fee = base.multiply(rate).setScale(2, RoundingMode.HALF_UP);
        if (fee.compareTo(MIN_FEE) < 0) {
            fee = MIN_FEE.setScale(2, RoundingMode.HALF_UP);
        }
        if (fee.compareTo(MAX_FEE) > 0) {
            fee = MAX_FEE.setScale(2, RoundingMode.HALF_UP);
        }
        return fee;
    }
}
