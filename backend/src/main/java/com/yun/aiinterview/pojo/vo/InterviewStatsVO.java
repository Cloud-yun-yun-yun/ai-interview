package com.yun.aiinterview.pojo.vo;

/** 首页面试统计：总次数 + 近七天次数 */
public record InterviewStatsVO(
        Long total,
        Long lastSevenDays
) {
}
