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
 * 企业面试对话记忆：一场正式考试里 AI 提的问题、候选人回答的文字版。
 * 与个人自助的 interview_memory 分开：这里按约面 / 邀请码 / 考试会话归属，不参与任何提示词记忆注入。
 */
@Data
@TableName("interview_dialogue")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewDialogue {

    /** 说话身份：AI 面试官 */
    public static final String ROLE_AI = "AI";
    /** 说话身份：候选人 */
    public static final String ROLE_USER = "USER";

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 逻辑外键 → appointment.id */
    private Long appointmentId;

    /** 该约面占用的邀请码（归一化原文，审计用） */
    private String inviteCode;

    /** 考试会话 id → interview_record.session_id */
    private String sessionId;

    /** AI / USER */
    private String role;

    /** 文字内容 */
    private String content;

    private LocalDateTime createTime;
}