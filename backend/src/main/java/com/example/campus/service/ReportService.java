package com.example.campus.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.campus.common.PageResult;
import com.example.campus.dto.AdminReportQueryRequest;
import com.example.campus.dto.ReportCreateRequest;
import com.example.campus.dto.ReportHandleRequest;
import com.example.campus.entity.Report;
import com.example.campus.vo.ReportVO;

public interface ReportService extends IService<Report> {

    /**
     * 提交举报（SRS 20）。
     */
    Long createReport(Long reporterId, ReportCreateRequest request);

    /** 管理端举报列表，可按状态与类型筛选 */
    PageResult<ReportVO> pageForAdmin(AdminReportQueryRequest query);

    /** 管理端举报详情，含被举报对象摘要 */
    ReportVO getDetailForAdmin(Long reportId);

    /**
     * 处理举报：给出结论（成立/驳回），成立时按需执行处置动作。
     * 举报单状态从 PENDING 一步推进到 RESOLVED 或 REJECTED。
     */
    void handle(Long reportId, Long handlerId, ReportHandleRequest request);
}
