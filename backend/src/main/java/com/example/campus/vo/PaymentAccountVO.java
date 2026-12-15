package com.example.campus.vo;

import com.example.campus.entity.UserPaymentAccount;
import com.example.campus.enums.PaymentChannel;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 收款方式视图对象。
 * accountNo 一律是脱敏值，完整账号只能通过 reveal 接口按交易维度获取。
 */
@Data
public class PaymentAccountVO {

    private Long id;

    private String channel;

    private String channelLabel;

    private String accountNoMasked;

    private String accountName;

    private Boolean isDefault;

    private Integer status;

    private LocalDateTime createdAt;

    public static PaymentAccountVO of(UserPaymentAccount account, String maskedAccountNo) {
        PaymentAccountVO vo = new PaymentAccountVO();
        vo.setId(account.getId());
        vo.setChannel(account.getChannel());
        PaymentChannel channel = PaymentChannel.of(account.getChannel());
        vo.setChannelLabel(channel == null ? account.getChannel() : channel.getLabel());
        vo.setAccountNoMasked(maskedAccountNo);
        vo.setAccountName(account.getAccountName());
        vo.setIsDefault(Integer.valueOf(1).equals(account.getIsDefault()));
        vo.setStatus(account.getStatus());
        vo.setCreatedAt(account.getCreatedAt());
        return vo;
    }
}
