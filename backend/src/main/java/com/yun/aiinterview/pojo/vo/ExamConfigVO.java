package com.yun.aiinterview.pojo.vo;

import java.time.LocalDateTime;

/**
 * 管理端语音面试配置列表项。
 */
public record ExamConfigVO(
        Long id,
        String configName,
        String directionId,
        String directionName,
        String voice,
        Integer durationMinutes,
        Long modelConfigId,
        String modelConfigLabel,
        String remark,
        LocalDateTime createTime
) {
}