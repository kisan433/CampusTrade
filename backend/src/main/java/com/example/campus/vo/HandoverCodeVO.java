package com.example.campus.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 生成交割码的响应。
 *
 * {@code code} 是**唯一一次**返回明文的地方：卖家当面出示给买家，
 * 平台不再提供任何"查询交割码"的接口，库里也只有哈希。
 */
@Data
public class HandoverCodeVO {

    /** 6 位数字码，当面出示给买家 */
    private String code;

    private Integer codeVersion;

    private LocalDateTime generatedAt;

    /** 提示文案，说明这一步的意义与不可外传 */
    private String notice;
}
