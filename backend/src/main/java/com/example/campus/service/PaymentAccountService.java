package com.example.campus.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.campus.dto.PaymentAccountSaveRequest;
import com.example.campus.entity.UserPaymentAccount;
import com.example.campus.vo.PaymentAccountRevealVO;
import com.example.campus.vo.PaymentAccountVO;

import java.util.List;

/**
 * 卖家收款方式。
 * 账号是敏感数据：列表一律脱敏；完整账号只在交易进入 RESERVED 后
 * 对该笔交易的买家开放，并且每次查看都写留痕。
 */
public interface PaymentAccountService extends IService<UserPaymentAccount> {

    /** 我的收款方式（脱敏） */
    List<PaymentAccountVO> listMine(Long userId);

    PaymentAccountVO create(Long userId, PaymentAccountSaveRequest request);

    PaymentAccountVO update(Long userId, Long accountId, PaymentAccountSaveRequest request);

    void delete(Long userId, Long accountId);

    void setDefault(Long userId, Long accountId);

    /** 买家在指定交易中查看卖家收款方式（脱敏列表） */
    List<PaymentAccountVO> listForBuyer(Long buyerId, Long tradeId);

    /** 买家获取完整账号，写访问留痕 */
    PaymentAccountRevealVO reveal(Long buyerId, Long tradeId, Long accountId);

    /** 账号脱敏：邮箱保首字符、手机/卡号保头尾 */
    String maskAccountNo(String channel, String accountNo);
}
