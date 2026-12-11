package com.yun.aiinterview.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 知识库对话会话。
 * 前端直连阿里云完成 AI 推理，本表只负责保存会话与记忆元数据。
 */
@Data
@TableName("rag_chat_session")
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RagChatSession {

    /** 会话 UUID，同时作为业务标识 */
    @TableId(value = "session_id", type = IdType.ASSIGN_UUID)
    private String sessionId;

    /** 归属用户，用于数据隔离 */
    @TableField("user_id")
    private Long userId;

    /** 会话名称（首条用户消息自动截断生成） */
    @TableField("session_name")
    private String sessionName;

    /** 当前选中的知识库 ID，为空表示纯对话 */
    @TableField("kb_id")
    private Long kbId;

    @TableField("create_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /** 最后一条消息时间，用于会话列表排序 */
    @TableField("update_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
