package com.yun.aiinterview.pojo.vo;

import java.time.LocalDateTime;

/**
 * 邀请码展示对象：code 为带分隔符的展示形态，rawCode 供复制入库形态。
 */
public record InviteCodeVO(
        Long id,
        String code,
        String rawCode,
        Long voiceConfigId,
        String voiceConfigName,
        Integer maxUses,
        Integer usedCount,
        LocalDateTime expireAt,
        String status,
        LocalDateTime createTime
) {
}