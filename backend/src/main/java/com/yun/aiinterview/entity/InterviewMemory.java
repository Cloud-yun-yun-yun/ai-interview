package com.yun.aiinterview.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 面试记忆：AI 面试官在某场面试里问过的完整问题。
 * 按 user_id + direction_id 归属，下次同方向面试编排提示词时注入，避免重复提问。
 */
@Data
@TableName("interview_memory")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewMemory {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 归属用户 */
    private Long userId;

    /** 来源面试会话 id */
    private String sessionId;

    /** 面试方向 id */
    private String directionId;

    /** AI 问过的完整问题文本 */
    private String content;

    private LocalDateTime createTime;
}
