package com.yun.aiinterview.pojo.vo;

import java.time.LocalDateTime;

/**
 * 管理端约面列表项：把配置名、简历名、邀请码都摊平，前端不用再查三次。
 */
public record AppointmentVO(
        Long id,
        String candidateName,
        String candidatePhone,
        Long voiceConfigId,
        String voiceConfigName,
        Long resumeId,
        String resumeName,
        Long inviteCodeId,
        String inviteCode,
        LocalDateTime interviewTime,
        String status,
        String remark,
        LocalDateTime createTime
) {
}