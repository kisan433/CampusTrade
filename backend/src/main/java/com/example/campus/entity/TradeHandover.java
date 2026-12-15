package com.example.campus.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 当面交割验证（SRS 交割留痕 / 计划书 6.3 的"钱货两清"加强）。
 *
 * 解决的根因问题：{@code trade.buyer_confirmed} / {@code seller_confirmed} 记录的是
 * "双方各自的声明"，不是"交割是否真的发生"。因此当面交易场景下，
 * 卖家谎称已交付、买家谎称未收到，双方陈述对称，管理员无从裁定。
 *
 * 做法是把交割变成一个**双方共同参与、只可能发生在现场**的事件：
 *   1. 卖家在预约时间到达后生成一个一次性 6 位数字码，明文只在生成响应里返回一次；
 *      库中只保存 BCrypt 哈希（同密码处理），即使库被读取也无法伪造核销。
 *   2. 买家只有当面从卖家处拿到这个码才能核销；核销时记录核销人、时间、
 *      可选经纬度与交接照片。
 *   3. 交易完成判定增加硬门槛：必须存在一条已核销的交割记录。
 *
 * 这样同时封住了两个方向的谎：
 *   - 卖家无法把码给一个没到场的买家，因此产生不了核销记录 → 拿不到钱；
 *   - 买家想赖账就必须放弃核销，而核销对他自己有利（他要拿到货）→ 动机弱。
 *
 * UNIQUE(trade_id) 保证一个交易只有一条有效交割记录；重新生成时不新增行，
 * 而是递增 code_version 并覆盖哈希，旧码立即失效。
 */
@Data
@TableName("trade_handover")
public class TradeHandover {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tradeId;

    /** 交割码的 BCrypt 哈希，绝不存明文 */
    private String codeHash;

    /** 码版本：卖家重新生成时递增，旧码随之失效 */
    private Integer codeVersion;

    /** 生成码的一方（卖家） */
    private Long generatedBy;

    private LocalDateTime generatedAt;

    /** 核销方（买家）与核销时间；未核销时为 null */
    private Long redeemedBy;

    private LocalDateTime redeemedAt;

    /** 核销时上报的经纬度（可选，用于事后交叉验证是否在约定交易点附近） */
    private BigDecimal redeemLat;

    private BigDecimal redeemLng;

    /** 买家核销时的备注（例如"已当面验货，屏幕有划痕"） */
    private String buyerRemark;

    /** 交接照片，JSON 数组字符串，最多 3 张，取自本站 /uploads/ 路径 */
    private String photoUrls;

    /** 核销失败次数，用于挡住对 6 位码的暴力尝试 */
    private Integer failedAttempts;

    /** 见 HandoverStatus */
    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
