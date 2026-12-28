package com.yun.aiinterview.pojo.vo;

import java.time.LocalDateTime;

/**
 * 候选人身份核验通过后展示的约面信息（第二张视图用）。
 * 字段全部来自约面 / 面试配置的快照，前端只做展示与设备授权。
 */
public record ExamInfoVO(
        String candidateName,
        String candidatePhone,
        /** 面试方向名称，如「后端开发工程师」 */
        String directionName,
        /** 考试配置名称，如「Java 后端-校招-标准场」 */
        String configName,
        /** 预计面试时长（分钟），为空表示不限时 */
        Integer durationMinutes,
        /** 预约的面试时间，可为空 */
        LocalDateTime interviewTime,
        /** 邀请码有效期截止时间，为空表示长期有效 */
        LocalDateTime expireAt,
        /** 约面绑定的候选人简历名称，可为空 */
        String resumeName,
        /** 约面备注（给候选人的提示） */
        String remark
) {
}