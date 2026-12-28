package com.yun.aiinterview.pojo.vo;

import java.time.LocalDateTime;

/**
 * 管理端：当前全局模型配置（只回显脱敏后的 Key，绝不返回明文）。
 */
public record ModelConfigVO(
        Long id,
        String provider,
        String keyMask,
        String workspaceId,
        String status,
        Boolean isDefault,
        LocalDateTime lastUsedAt,
        LocalDateTime updateTime
) {
}