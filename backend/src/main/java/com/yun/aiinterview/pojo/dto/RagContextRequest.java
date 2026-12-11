package com.yun.aiinterview.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class RagContextRequest {

    /** 会话 ID，用于读取历史记忆并校验归属 */
    @NotBlank(message = "sessionId 不能为空")
    private String sessionId;

    /** 本次对话使用的知识库 ID，可为空（纯对话） */
    private Long kbId;

    /** 用户当前问题 */
    @NotBlank(message = "question 不能为空")
    private String question;
}
