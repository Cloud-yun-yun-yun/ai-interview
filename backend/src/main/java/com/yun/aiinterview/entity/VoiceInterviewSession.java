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
 * 个人自助面试会话：点击开始即登记，sessionId 作为前端路径参数进入面试页。
 * 只用于体验练手 —— 不计时、不留考试过程、不挂录像、不关联约面。
 * 企业端正式考试见 {@link InterviewRecord}。
 */
@Data
@TableName("voice_interview_session")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VoiceInterviewSession {

    /** 已登记 */
    public static final String STATUS_CREATED = "CREATED";
    /** 已结束（退出即结束，无"进行中"中间态） */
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

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}