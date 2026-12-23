package com.yun.aiinterview.pojo.dto;

import lombok.Data;

/**
 * 知识库对话流式请求：一次性把本轮需要的全部业务参数带上。
 * 知识库、模型都只对「这一轮」生效，不与会话强绑定。
 */
@Data
public class RagChatStreamRequest {

    /** 会话 UUID */
    private String sessionId;
    /** 用户问题 */
    private String question;
    /** 本轮选中的知识库，为空表示纯聊天 */
    private Long knowledgeBaseId;
    /** 对话模型配置（前端传） */
    private ModelEndpointConfig chatModel;
    /** 嵌入模型配置（前端传），选择知识库时必填 */
    private ModelEndpointConfig embeddingModel;
}