package com.yun.aiinterview.scheduler;

import com.yun.aiinterview.entity.KnowledgeBase;
import com.yun.aiinterview.pojo.vo.AsyncTaskStatus;
import com.yun.aiinterview.service.FileService;
import com.yun.aiinterview.service.FileStorageService;
import com.yun.aiinterview.service.KnowledgeBaseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/** 消息重试：只保留知识库向量化任务的兜底恢复 */
@Component
@Slf4j
@RequiredArgsConstructor
public class MessageRetryTask {
    private static final long QUEUED_STALE_MINUTES = 2;
    private final KnowledgeBaseService knowledgeBaseService;
    private final FileStorageService fileStorageService;
    private final FileService fileService;

    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void retryMessages() {
        recoverKbVectorTask(LocalDateTime.now().minusMinutes(QUEUED_STALE_MINUTES));
    }

    private void recoverKbVectorTask(LocalDateTime threshold) {
        List<KnowledgeBase> kbs = knowledgeBaseService
                .lambdaQuery()
                .eq(KnowledgeBase::getVectorStatus, AsyncTaskStatus.PENDING)
                .lt(KnowledgeBase::getVectorStatusUpdatedAt, threshold)
                .list();
        if (!kbs.isEmpty()) {
            for (KnowledgeBase kb : kbs) {
                byte[] bytes = fileStorageService.downloadFile(kb.getStorageKey());
                String content = fileService.parseText(bytes, kb.getName());
                knowledgeBaseService.sendGenerateTask(kb.getId(), content);
                log.info("重启知识库{}的向量生成任务", kb.getId());
            }
        }
    }
}
