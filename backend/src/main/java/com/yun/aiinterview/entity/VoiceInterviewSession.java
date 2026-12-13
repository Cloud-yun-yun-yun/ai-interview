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
 * 语音面试会话：点击开始时登记，sessionId 作为前端路径参数进入面试页。
 * 实时面试，退出即结束（无"进行中"中间态）。
 */
@Data
@TableName("voice_interview_session")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VoiceInterviewSession {

    public static final String STATUS_CREATED = "CREATED";
    public static final String STATUS_FINISHED = "FINISHED";

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 会话 UUID，业务标识 */
    private String sessionId;

    private Long userId;

    /** 面试方向 id */
    private String directionId;

    /** 面试方向名称（冗余展示） */
    private String directionName;

    /** 简历 id，可为空 */
    private Long resumeId;

    /** 简历名称（冗余展示） */
    private String resumeName;

    /** CREATED / FINISHED */
    private String sessionStatus;

    /** 面试时长（秒） */
    private Integer durationSeconds;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
