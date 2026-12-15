package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.campus.dto.PaymentAccountSaveRequest;
import com.example.campus.entity.PaymentAccountViewLog;
import com.example.campus.entity.Trade;
import com.example.campus.entity.UserPaymentAccount;
import com.example.campus.enums.PaymentChannel;
import com.example.campus.enums.TradeStatus;
import com.example.campus.exception.BusinessException;
import com.example.campus.mapper.PaymentAccountViewLogMapper;
import com.example.campus.mapper.TradeMapper;
import com.example.campus.mapper.UserPaymentAccountMapper;
import com.example.campus.service.PaymentAccountService;
import com.example.campus.vo.PaymentAccountRevealVO;
import com.example.campus.vo.PaymentAccountVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PaymentAccountServiceImpl extends ServiceImpl<UserPaymentAccountMapper, UserPaymentAccount>
        implements PaymentAccountService {

    private final TradeMapper tradeMapper;
    private final PaymentAccountViewLogMapper viewLogMapper;

    // ==================== 卖家自己维护 ====================

    @Override
    public List<PaymentAccountVO> listMine(Long userId) {
        return toVOs(listEnabledByUser(userId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentAccountVO create(Long userId, PaymentAccountSaveRequest request) {
        UserPaymentAccount account = new UserPaymentAccount();
        account.setUserId(userId);
        applyRequest(account, request);
        account.setStatus(1);

        // 第一个收款方式自动设为默认，省掉用户多点一次
        boolean first = this.count(new LambdaQueryWrapper<UserPaymentAccount>()
                .eq(UserPaymentAccount::getUserId, userId)) == 0;
        account.setIsDefault(Boolean.TRUE.equals(request.getIsDefault()) || first ? 1 : 0);
        this.save(account);

        if (Integer.valueOf(1).equals(account.getIsDefault())) {
            clearOtherDefaults(userId, account.getId());
        }
        return PaymentAccountVO.of(account, maskAccountNo(account.getChannel(), account.getAccountNo()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentAccountVO update(Long userId, Long accountId, PaymentAccountSaveRequest request) {
        UserPaymentAccount existing = getOwnedAccount(userId, accountId);
        UserPaymentAccount update = new UserPaymentAccount();
        update.setId(existing.getId());
        applyRequest(update, request);
        update.setIsDefault(Boolean.TRUE.equals(request.getIsDefault()) ? 1 : existing.getIsDefault());
        this.updateById(update);

        if (Boolean.TRUE.equals(request.getIsDefault())) {
            clearOtherDefaults(userId, existing.getId());
        }
        UserPaymentAccount latest = this.getById(existing.getId());
        return PaymentAccountVO.of(latest, maskAccountNo(latest.getChannel(), latest.getAccountNo()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long userId, Long accountId) {
        UserPaymentAccount existing = getOwnedAccount(userId, accountId);
        this.removeById(existing.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setDefault(Long userId, Long accountId) {
        UserPaymentAccount existing = getOwnedAccount(userId, accountId);
        UserPaymentAccount update = new UserPaymentAccount();
        update.setId(existing.getId());
        update.setIsDefault(1);
        this.updateById(update);
        clearOtherDefaults(userId, existing.getId());
    }

    // ==================== 买家在交易中查看 ====================

    @Override
    public List<PaymentAccountVO> listForBuyer(Long buyerId, Long tradeId) {
        Trade trade = requireRevealableTrade(buyerId, tradeId);
        return toVOs(listEnabledByUser(trade.getSellerId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentAccountRevealVO reveal(Long buyerId, Long tradeId, Long accountId) {
        Trade trade = requireRevealableTrade(buyerId, tradeId);

        UserPaymentAccount account = accountId == null ? null : this.getById(accountId);
        if (account == null || !account.getUserId().equals(trade.getSellerId())
                || !Integer.valueOf(1).equals(account.getStatus())) {
            throw new BusinessException("收款方式不存在或已停用");
        }

        LocalDateTime now = LocalDateTime.now();
        // 完整账号属于敏感数据，每次查看都留痕，纠纷时可作为证据
        PaymentAccountViewLog log = new PaymentAccountViewLog();
        log.setAccountId(account.getId());
        log.setTradeId(tradeId);
        log.setViewerId(buyerId);
        viewLogMapper.insert(log);

        PaymentAccountRevealVO vo = new PaymentAccountRevealVO();
        vo.setId(account.getId());
        vo.setChannel(account.getChannel());
        PaymentChannel channel = PaymentChannel.of(account.getChannel());
        vo.setChannelLabel(channel == null ? account.getChannel() : channel.getLabel());
        vo.setAccountNo(account.getAccountNo());
        vo.setAccountName(account.getAccountName());
        vo.setViewedAt(now);
        return vo;
    }

    @Override
    public String maskAccountNo(String channel, String accountNo) {
        if (!StringUtils.hasText(accountNo)) {
            return "";
        }
        String value = accountNo.trim();
        if (value.contains("@")) {
            // 邮箱：只保留首字符与域名，z***@qq.com
            int at = value.indexOf('@');
            return value.substring(0, 1) + "***" + value.substring(at);
        }
        if (value.length() <= 4) {
            return "****";
        }
        if (value.length() <= 8) {
            return value.substring(0, 2) + "****" + value.substring(value.length() - 2);
        }
        // 手机号与银行卡：都保留头 3 尾 4，避免暴露中间位数
        return value.substring(0, 3) + "****" + value.substring(value.length() - 4);
    }

    // ==================== 内部方法 ====================

    private List<UserPaymentAccount> listEnabledByUser(Long userId) {
        LambdaQueryWrapper<UserPaymentAccount> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserPaymentAccount::getUserId, userId)
                .eq(UserPaymentAccount::getStatus, 1)
                .orderByDesc(UserPaymentAccount::getIsDefault)
                .orderByDesc(UserPaymentAccount::getId);
        return this.list(wrapper);
    }

    private List<PaymentAccountVO> toVOs(List<UserPaymentAccount> accounts) {
        return accounts.stream()
                .map(a -> PaymentAccountVO.of(a, maskAccountNo(a.getChannel(), a.getAccountNo())))
                .toList();
    }

    private void applyRequest(UserPaymentAccount account, PaymentAccountSaveRequest request) {
        PaymentChannel channel = PaymentChannel.of(request.getChannel());
        if (channel == null) {
            throw new BusinessException("收款渠道不合法");
        }
        String accountNo = request.getAccountNo() == null ? "" : request.getAccountNo().trim();
        if (!StringUtils.hasText(accountNo)) {
            throw new BusinessException("请填写收款账号");
        }
        account.setChannel(channel.name());
        account.setAccountNo(accountNo);
        account.setAccountName(request.getAccountName().trim());
    }

    private UserPaymentAccount getOwnedAccount(Long userId, Long accountId) {
        UserPaymentAccount account = accountId == null ? null : this.getById(accountId);
        if (account == null) {
            throw new BusinessException("收款方式不存在");
        }
        if (!account.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权操作他人的收款方式");
        }
        return account;
    }

    private void clearOtherDefaults(Long userId, Long keepId) {
        this.baseMapper.update(null, new LambdaUpdateWrapper<UserPaymentAccount>()
                .eq(UserPaymentAccount::getUserId, userId)
                .ne(UserPaymentAccount::getId, keepId)
                .set(UserPaymentAccount::getIsDefault, 0));
    }

    /**
     * 只有该笔交易的买家、且交易已进入 RESERVED 及之后，才能查看卖家收款信息。
     * 这是隐私边界：任何其他用户都拿不到完整账号。
     */
    private Trade requireRevealableTrade(Long buyerId, Long tradeId) {
        Trade trade = tradeId == null ? null : tradeMapper.selectById(tradeId);
        if (trade == null) {
            throw new BusinessException("交易不存在");
        }
        if (!trade.getBuyerId().equals(buyerId)) {
            throw new BusinessException(403, "只有该笔交易的买家可以查看卖家收款信息");
        }
        TradeStatus status = TradeStatus.of(trade.getStatus());
        boolean revealed = TradeStatus.RESERVED.name().equals(trade.getStatus())
                || TradeStatus.MEETING.name().equals(trade.getStatus())
                || TradeStatus.COMPLETED.name().equals(trade.getStatus());
        if (!revealed || status == null) {
            throw new BusinessException("双方达成一致后才能查看卖家收款信息");
        }
        return trade;
    }
}
