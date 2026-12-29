package com.yun.aiinterview.pojo.vo;

import java.util.List;

/**
 * 管理端工作台指标：看约面进度，以及每天完成了多少人、累计完成趋势。
 */
public record DashboardStatsVO(
        long totalAppointments,
        long awaitingExam,
        long inProgress,
        long finished,
        List<CompletionDayVO> completionTrend
) {

    /** 某一天完成人数与累计完成人数（横轴按天连续，没完成的日子也补 0） */
    public record CompletionDayVO(String date, String label, long count, long total) {
    }
}