package com.yun.aiinterview.pojo.vo;

import java.util.List;

/**
 * 管理端工作台指标：既回答「现在要做什么」，也回答「哪天忙、哪天能约」。
 * 只给人数，不给比例上限；趋势只做未来 14 天的排期，不做历史曲线。
 */
public record DashboardStatsVO(
        long availableCodes,
        long pendingInvite,
        long awaitingExam,
        long inProgress,
        long finished,
        List<ScheduleDayVO> schedule,
        RecordStatusVO recordStatus
) {

    /** 未来某一天的面试排期：当天几个人、分别是谁，用来避开扎堆 */
    public record ScheduleDayVO(String date, String label, String weekday, long count, List<String> names) {
    }

    /** 面试记录状态构成：已完成 / 进行中 / 中断 / 未开始（还没有录像可看） */
    public record RecordStatusVO(long finished, long inProgress, long aborted, long notStarted) {
    }
}