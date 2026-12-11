package com.yun.aiinterview.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * AI 基础设施配置：只保留知识库向量化 / RAG 检索需要的 PgVectorStore。
 * 对话大模型由前端用用户自己的 Key 直连，后端不再持有 ChatClient。
 */
@Configuration
@Slf4j
public class AiConfig {

    @Bean("qaVectorStore")
    public VectorStore qaVectorStore(JdbcTemplate jdbcTemplate,
                                     @Qualifier("openAiEmbeddingModel") EmbeddingModel embeddingModel) {
        return PgVectorStore.builder(jdbcTemplate, embeddingModel)
                .vectorTableName("vector_qa")
                .dimensions(1024)
                .initializeSchema(true)
                .build();
    }
}
