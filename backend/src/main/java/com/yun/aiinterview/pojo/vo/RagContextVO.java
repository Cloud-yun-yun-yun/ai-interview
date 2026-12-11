package com.yun.aiinterview.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 对话上下文：后端完成 RAG 检索 + 历史记忆组装，
 * 直接返回 OpenAI 兼容的 messages 数组，前端原样发给阿里云流式接口。
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RagContextVO {

    /** OpenAI 兼容消息列表：system / user / assistant */
    private List<MessageItem> messages;

    /** 命中的知识库片段，供前端展示引用来源 */
    private List<SourceItem> sources;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class MessageItem {
        private String role;
        private String content;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class SourceItem {
        private String content;
        private Double score;
    }
}
