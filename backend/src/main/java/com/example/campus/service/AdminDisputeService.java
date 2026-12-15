package com.example.campus.service;

import com.example.campus.dto.RefundResolutionRequest;
import com.example.campus.vo.AdminDisputeDetailVO;
import com.example.campus.vo.DisputeResolutionVO;

/**
 * 管理端超时争议处理（当前覆盖退货协商超时 NEEDS_MANUAL）。
 * 管理员可裁定退款成立 / 不成立 / 退回继续协商，并记录裁定金额与理由。
 */
public interface AdminDisputeService {

    /** 争议详情：证据包（退货方案、支付记录、留言时间线、历史裁决） */
    AdminDisputeDetailVO detail(Long tradeId);

    /** 裁决并留痕 */
    DisputeResolutionVO resolve(Long tradeId, Long handlerId, RefundResolutionRequest request);

    /** 待处理争议数（仪表盘卡片用） */
    long countPending();
}
