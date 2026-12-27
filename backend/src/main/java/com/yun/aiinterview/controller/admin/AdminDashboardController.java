package com.yun.aiinterview.controller.admin;

import com.yun.aiinterview.pojo.vo.DashboardStatsVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.DashboardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端：工作台统计。
 */
@RestController
@RequestMapping("/api/admin/dashboard")
@Slf4j
@RequiredArgsConstructor
public class AdminDashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/stats")
    public Result<DashboardStatsVO> stats() {
        return Result.success(dashboardService.stats());
    }
}