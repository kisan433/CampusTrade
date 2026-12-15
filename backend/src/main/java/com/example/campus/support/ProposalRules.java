package com.example.campus.support;

import com.example.campus.dto.ProposalCreateRequest;
import com.example.campus.enums.PayTiming;
import com.example.campus.enums.PaymentChannel;
import com.example.campus.exception.BusinessException;
import org.springframework.util.StringUtils;

/**
 * 交易方案的纯校验规则（SRS 13 / 15）。
 *
 * 从 TradeServiceImpl 里抽出来，是为了让状态机最容易出错的那部分能被单元测试直接覆盖：
 * 这些规则不查库、不依赖 Spring 容器，测起来不需要数据库。
 *
 * 唯一留在服务层的是"选了预设交易点就必须真实存在且启用"——那条要查库。
 */
public final class ProposalRules {

    private ProposalRules() {
    }

    /**
     * 校验方案里与数据库无关的规则；不通过时抛 BusinessException。
     */
    public static void validate(ProposalCreateRequest request) {
        if (request == null) {
            throw new BusinessException("方案内容不能为空");
        }
        if (request.getCampusLocationId() == null && !StringUtils.hasText(request.getLocationText())) {
            throw new BusinessException("请选择校园交易点或填写交易地点");
        }
        if (request.getTradeTimeEnd() != null
                && request.getTradeTimeStart() != null
                && request.getTradeTimeEnd().isBefore(request.getTradeTimeStart())) {
            throw new BusinessException("结束时间不能早于开始时间");
        }
        // 支付约定同样是方案的一部分：渠道与时机必须在白名单内
        if (StringUtils.hasText(request.getPayChannel()) && PaymentChannel.of(request.getPayChannel()) == null) {
            throw new BusinessException("支付渠道不合法");
        }
        if (StringUtils.hasText(request.getPayTiming()) && PayTiming.of(request.getPayTiming()) == null) {
            throw new BusinessException("付款时机不合法");
        }
        if (request.getDepositAmount() != null) {
            if (request.getDepositAmount().signum() <= 0) {
                throw new BusinessException("定金或订金金额必须大于0");
            }
            if (request.getPrice() != null && request.getDepositAmount().compareTo(request.getPrice()) >= 0) {
                throw new BusinessException("定金或订金必须小于成交价，全款请留空");
            }
        }
    }
}
