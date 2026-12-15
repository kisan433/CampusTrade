package com.example.campus.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 交割验证信息，随交易详情一起返回。
 *
 * 字段设计上刻意区分"声明"与"事实"：
 *   - {@code issued}/{@code redeemed} 是**事件**，由服务端在生成/核销时写入；
 *   - {@code code} 明文**从不返回**，只在生成接口的响应里出现一次。
 *
 * 前端据此渲染"等待卖家出码 / 出示此码给买家 / 核销交割码"三种界面，
 * 后端每个写接口仍会独立重新校验（计划书 17.4）。
 */
@Data
public class HandoverVO {

    private Long id;

    private Long tradeId;

    /** 见 HandoverStatus：ISSUED / REDEEMED / CANCELLED */
    private String status;

    private Integer codeVersion;

    private LocalDateTime generatedAt;

    private LocalDateTime redeemedAt;

    /** 核销方昵称，便于管理员与对方确认是谁核销的 */
    private String redeemedByNickname;

    /** 是否上报了核销位置（经纬度只落库用于事后交叉验证，不回显精确数值） */
    private Boolean locationCaptured;

    /** 交接照片路径列表 */
    private java.util.List<String> photoUrls;

    /** 买家核销备注 */
    private String buyerRemark;

    // ---- 当前用户此刻可执行的动作 ----

    /** 当前用户（卖家）能否生成/重新生成交割码 */
    private Boolean canIssueCode;

    /** 当前用户（买家）能否核销交割码 */
    private Boolean canRedeem;

    /** 交割是否已成立——这是交易完成的硬门槛 */
    private Boolean verified;
}
