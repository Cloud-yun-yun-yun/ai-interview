package com.yun.aiinterview.pojo.vo;

/**
 * 面试记录列表项：字段对齐前端面试记录表头。
 *
 * @param sessionId 会话 id（路径参数用）
 * @param directionName 面试方向
 * @param resumeName 简历名称（未选简历为空）
 * @param sessionStatus CREATED / FINISHED
 * @param durationSeconds 面试时长（秒）
 * @param resumeId 简历 id
 * @param createTime 创建时间（yyyy-MM-dd HH:mm:ss）
 */
public record VoiceSessionVO(
        String sessionId,
        String directionName,
        String resumeName,
        String sessionStatus,
        Integer durationSeconds,
        Long resumeId,
        String createTime
) {
}
