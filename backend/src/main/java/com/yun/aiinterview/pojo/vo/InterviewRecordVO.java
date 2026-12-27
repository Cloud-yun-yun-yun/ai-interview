package com.yun.aiinterview.pojo.vo;

import java.time.LocalDateTime;

/**
 * 管理端面试记录列表项：字段全部来自 interview_record 的快照，不再回表关联约面/配置。
 */
public record InterviewRecordVO(
        String sessionId,
        Long appointmentId,
        String candidateName,
        String candidatePhone,
        String directionId,
        String directionName,
        String resumeName,
        Integer durationMinutes,
        Integer durationSeconds,
        LocalDateTime startTime,
        LocalDateTime endTime,
        String sessionStatus,
        String videoStatus,
        LocalDateTime createTime
) {
}