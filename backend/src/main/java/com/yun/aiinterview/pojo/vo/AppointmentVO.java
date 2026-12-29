package com.yun.aiinterview.pojo.vo;

import java.time.LocalDateTime;

/**
 * 管理端约面列表项：配置名、简历名、邀请码直接读本表 / 批量补名称，不再单独联查邀请码表。
 */
public record AppointmentVO(
        Long id,
        String candidateName,
        String candidatePhone,
        Long voiceConfigId,
        String voiceConfigName,
        Long resumeId,
        String resumeName,
        String inviteCode,
        LocalDateTime interviewTime,
        String status,
        String remark,
        LocalDateTime createTime
) {
}