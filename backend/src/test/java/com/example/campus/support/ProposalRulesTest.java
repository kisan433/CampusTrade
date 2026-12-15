package com.example.campus.support;

import com.example.campus.dto.ProposalCreateRequest;
import com.example.campus.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 交易方案的纯校验规则（SRS 13 / 15）。
 * 不查库、不起容器，直接覆盖状态机里最容易出错的输入校验。
 */
class ProposalRulesTest {

    private ProposalCreateRequest validRequest() {
        ProposalCreateRequest request = new ProposalCreateRequest();
        request.setPrice(new BigDecimal("200"));
        request.setTradeDate(LocalDate.now().plusDays(1));
        request.setTradeTimeStart(LocalTime.of(18, 0));
        request.setTradeTimeEnd(LocalTime.of(19, 0));
        request.setCampusLocationId(1L);
        request.setPayChannel("ALIPAY");
        request.setPayTiming("ON_SITE");
        return request;
    }

    @Test
    @DisplayName("既没选校园交易点也没填地点时拒绝")
    void rejectsWhenNoLocation() {
        ProposalCreateRequest request = validRequest();
        request.setCampusLocationId(null);
        request.setLocationText("  ");

        assertThatThrownBy(() -> ProposalRules.validate(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("请选择校园交易点或填写交易地点");
    }

    @Test
    @DisplayName("自定义地点同样可以提交（只要填了文字）")
    void acceptsCustomLocationText() {
        ProposalCreateRequest request = validRequest();
        request.setCampusLocationId(null);
        request.setLocationText("宿舍楼下快递点");

        assertThatCode(() -> ProposalRules.validate(request)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("结束时间早于开始时间时拒绝")
    void rejectsReversedTimeRange() {
        ProposalCreateRequest request = validRequest();
        request.setTradeTimeStart(LocalTime.of(19, 0));
        request.setTradeTimeEnd(LocalTime.of(18, 0));

        assertThatThrownBy(() -> ProposalRules.validate(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("结束时间不能早于开始时间");
    }

    @Test
    @DisplayName("支付渠道或付款时机不在白名单内时拒绝")
    void rejectsUnknownPayOptions() {
        ProposalCreateRequest badChannel = validRequest();
        badChannel.setPayChannel("BITCOIN");
        ProposalCreateRequest badTiming = validRequest();
        badTiming.setPayTiming("WHENEVER");

        assertThatThrownBy(() -> ProposalRules.validate(badChannel))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("支付渠道不合法");
        assertThatThrownBy(() -> ProposalRules.validate(badTiming))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("付款时机不合法");
    }

    @Test
    @DisplayName("定金必须大于 0 且小于成交价")
    void rejectsInvalidDeposit() {
        ProposalCreateRequest zero = validRequest();
        zero.setDepositAmount(new BigDecimal("0"));
        ProposalCreateRequest notLessThanPrice = validRequest();
        notLessThanPrice.setDepositAmount(new BigDecimal("200"));

        assertThatThrownBy(() -> ProposalRules.validate(zero))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("定金或订金金额必须大于0");
        assertThatThrownBy(() -> ProposalRules.validate(notLessThanPrice))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("定金或订金必须小于成交价");
    }
}
