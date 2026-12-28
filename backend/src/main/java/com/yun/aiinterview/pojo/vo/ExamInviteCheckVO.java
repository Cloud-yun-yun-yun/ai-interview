package com.yun.aiinterview.pojo.vo;

import java.time.LocalDateTime;

/**
 * 邀请码校验通过后的回执：只回码本身的信息，不泄露约面里的候选人隐私。
 *
 * @param code        归一化后的码（大写、无分隔符），后续步骤原样带回
 * @param codeDisplay 展示用格式（每 4 位一个横线）
 * @param expireAt    邀请码有效期截止时间，为空表示长期有效
 */
public record ExamInviteCheckVO(
        String code,
        String codeDisplay,
        LocalDateTime expireAt
) {
}