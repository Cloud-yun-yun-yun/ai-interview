package com.yun.aiinterview.pojo.vo;

import java.time.LocalDateTime;

/**
 * 企业面试会话：登记（点击进入面试）后返回，考试页凭 sessionId 加载与开始。
 *
 * @param sessionId        会话 UUID，考试页路径参数
 * @param candidateName    候选人姓名快照
 * @param directionId      面试方向 id
 * @param directionName    面试方向名称
 * @param configName       考试配置名称
 * @param resumeName       简历名称，可空
 * @param durationMinutes  计划时长（分钟），可空=不限时
 * @param voice            面试官音色
 * @param sessionStatus    CREATED / IN_PROGRESS / FINISHED / ABORTED
 * @param startTime        进入考试时间（开始计时的时间）
 * @param remainingSeconds 计划时长内剩余秒数，可空（不限时或还没开始）
 * @param instructions     后端编排好的系统提示词，直接注入全模态模型
 */
public record ExamSessionVO(
        String sessionId,
        String candidateName,
        String directionId,
        String directionName,
        String configName,
        String resumeName,
        Integer durationMinutes,
        String voice,
        String sessionStatus,
        LocalDateTime startTime,
        Long remainingSeconds,
        String instructions
) {
}