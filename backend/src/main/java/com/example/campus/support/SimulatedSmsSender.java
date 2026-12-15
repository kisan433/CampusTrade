package com.example.campus.support;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 模拟短信通道：不真实发送，只写一条日志，恒返回成功。
 *
 * 站内通知是真实写库的，所以即使短信通道是模拟的，"提醒"这件事本身不会丢：
 * 对方下次轮询/刷新页面就能看到。日志里不输出手机号明文。
 */
@Slf4j
@Component
public class SimulatedSmsSender implements SmsSender {

    @Override
    public boolean send(String phone, String content) {
        log.info("模拟短信下发：接收方手机号已脱敏，正文长度={} 字符（未接真实网关）",
                content == null ? 0 : content.length());
        return true;
    }
}
