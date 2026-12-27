package com.yun.aiinterview.pojo.vo;

import java.time.LocalDateTime;

/**
 * 邀请码展示对象：code 为带分隔符的展示形态，rawCode 供复制入库形态。
 * 状态现算（已禁用 > 已过期 > 已分配 > 可用）：
 *   enabled 与 expireAt 是码自身的属性，appointmentId/usedAt 表示它被谁占用了。
 */
public record InviteCodeVO(
        Long id,
        String code,
        String rawCode,
        LocalDateTime expireAt,
        Boolean enabled,
        Long appointmentId,
        String candidateName,
        LocalDateTime usedAt,
        LocalDateTime createTime
) {
}