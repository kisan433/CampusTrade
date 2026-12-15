package com.example.campus.support;

/**
 * 短信发送通道。
 *
 * 课程项目不接真实短信网关，默认实现是 {@link SimulatedSmsSender}：只记录不真发。
 * 把这里抽成接口，是为了让"模拟"成为一处明确的边界而不是散在业务代码里的注释——
 * 上线时新增一个实现类（并替换默认实现）即可，业务代码不需要改动。
 */
public interface SmsSender {

    /**
     * 下发一条提醒短信。
     *
     * @param phone   接收方手机号（明文，实现内部自己负责脱敏日志）
     * @param content 短信正文
     * @return 通道是否受理成功；失败时调用方应如实标注为未发送成功
     */
    boolean send(String phone, String content);
}
