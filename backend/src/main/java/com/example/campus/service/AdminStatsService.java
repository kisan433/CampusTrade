package com.example.campus.service;

import com.example.campus.vo.AdminStatsVO;

public interface AdminStatsService {

    /** 管理后台首页计数（SRS 22.1） */
    AdminStatsVO getStats();
}
