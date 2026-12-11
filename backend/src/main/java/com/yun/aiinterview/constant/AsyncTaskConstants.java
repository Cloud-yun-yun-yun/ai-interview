package com.yun.aiinterview.constant;

/** 异步任务常量：只保留知识库上传向量化队列所需项 */
public class AsyncTaskConstants {

    public static final String FIELD_RETRY_COUNT = "retryCount";
    public static final String FIELD_KB_ID = "kbId";
    public static final String FIELD_CONTENT = "content";

    /** 最大重试次数 */
    public static final int MAX_RETRY_COUNT = 3;
    /** 每次拉取的消息批次大小 */
    public static final int BATCH_SIZE = 10;
    /** 消费者轮询间隔（毫秒） */
    public static final long POLL_INTERVAL_MS = 1000;
    /** Pending 消息空闲超过该时间后允许被当前消费者认领（毫秒） */
    public static final long PENDING_IDLE_TIMEOUT_MS = 5 * 60 * 1000;
    /** 每轮最多回收的 pending 消息数 */
    public static final int PENDING_CLAIM_BATCH_SIZE = 10;
    /** Stream 最大长度（自动裁剪旧消息，防止无限增长） */
    public static final int STREAM_MAX_LEN = 1000;

    /** 知识库向量化 Stream Key */
    public static final String KB_VECTORIZE_STREAM_KEY = "knowledgebase:vectorize:stream";
    /** 知识库向量化 Consumer Group 名称 */
    public static final String KB_VECTORIZE_GROUP_NAME = "vectorize-group";
    /** 知识库向量化 Consumer 名称前缀 */
    public static final String KB_VECTORIZE_CONSUMER_PREFIX = "vectorize-consumer-";
}
