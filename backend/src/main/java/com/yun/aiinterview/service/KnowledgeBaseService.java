package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import com.yun.aiinterview.utils.SecurityUtil;
import com.yun.aiinterview.entity.KnowledgeBase;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.KnowledgeBaseMapper;
import com.yun.aiinterview.pojo.vo.AsyncTaskStatus;
import com.yun.aiinterview.pojo.vo.KnowledgeBaseVO;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TextSplitter;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Slf4j
@Service
public class KnowledgeBaseService extends ServiceImpl<KnowledgeBaseMapper, KnowledgeBase> {

    /** 允许上传的知识库文件扩展名白名单 */
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "md", "markdown", "txt", "html", "htm",
            "doc", "docx", "ppt", "pptx", "xls", "xlsx");
    private static final int MAX_BATCH_SIZE = 10;
    private static final String METADATA_KB_ID = "kb_id";
    private static final String VECTOR_TABLE = "vector_qa";

    private final KnowledgeBaseMapper knowledgeBaseMapper;
    private final FileService fileService;
    private final TextSplitter textSplitter = TokenTextSplitter.builder().build();
    private final VectorStore vectorStore;
    private final JdbcTemplate jdbcTemplate;

    public KnowledgeBaseService(KnowledgeBaseMapper knowledgeBaseMapper,
                                FileService fileService,
                                @Qualifier("qaVectorStore") VectorStore vectorStore,
                                JdbcTemplate jdbcTemplate) {
        this.knowledgeBaseMapper = knowledgeBaseMapper;
        this.fileService = fileService;
        this.vectorStore = vectorStore;
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 上传知识库文件：校验 -> 去重 -> 解析文本 -> 存库 -> 虚拟线程异步向量化。
     * 不依赖 Redis：事务提交后开一个虚拟线程跑向量化，状态直接更新到库。
     */
    @Transactional
    public KnowledgeBase upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "文件为空");
        }
        if (file.getSize() <= 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "文件内容为空");
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "文件名不能为空");
        }
        String extension = extensionOf(originalFilename);
        if (extension == null || !ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "文件格式不支持，请上传 PDF、Word、Markdown 或 TXT 等文档格式");
        }

        String fileHash = fileService.calculateHash(file);
        Long existsCount = knowledgeBaseMapper.selectCount(
                new LambdaQueryWrapper<KnowledgeBase>()
                        .eq(KnowledgeBase::getFileHash, fileHash));
        if (existsCount != null && existsCount > 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "该知识库已上传过，请勿重复上传");
        }

        String content = fileService.parseText(file);

        KnowledgeBase kb = new KnowledgeBase();
        kb.setFileHash(fileHash);
        kb.setName(stemOf(originalFilename));
        kb.setUserId(SecurityUtil.getCurrentUserId());
        kb.setOriginalFilename(originalFilename);
        kb.setFileSize(file.getSize());
        kb.setContentType(file.getContentType());
        kb.setContent(content);
        kb.setUploadedAt(LocalDateTime.now());
        kb.setVectorStatus(AsyncTaskStatus.PENDING);
        kb.setVectorStatusUpdatedAt(LocalDateTime.now());
        kb.setChunkCount(0);
        save(kb);

        Long kbId = kb.getId();
        // 事务提交后再异步向量化，避免虚拟线程读不到刚插入的记录
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    vectorizeAsync(kbId, content);
                }
            });
        } else {
            vectorizeAsync(kbId, content);
        }

        log.info("知识库文件入库成功，已提交向量化任务: kbId={}", kbId);
        return kb;
    }

    /** 用虚拟线程异步执行向量化，Java 21 原生、无线程池配置、无 Redis */
    private void vectorizeAsync(Long kbId, String content) {
        Thread.ofVirtual()
                .name("kb-vectorize-" + kbId)
                .start(() -> {
                    try {
                        int chunks = vectorizeAndStore(kbId, content);
                        updateVectorStatus(kbId, AsyncTaskStatus.COMPLETED, chunks);
                        log.info("知识库向量化完成: kbId={}, chunks={}", kbId, chunks);
                    } catch (Exception e) {
                        log.error("知识库向量化失败: kbId={}", kbId, e);
                        updateVectorStatus(kbId, AsyncTaskStatus.FAILED, 0);
                    }
                });
    }

    /** 简单更新向量化状态，不引入分布式锁状态机 */
    private void updateVectorStatus(Long kbId, AsyncTaskStatus status, int chunkCount) {
        KnowledgeBase kb = new KnowledgeBase();
        kb.setId(kbId);
        kb.setVectorStatus(status);
        kb.setVectorStatusUpdatedAt(LocalDateTime.now());
        kb.setChunkCount(chunkCount);
        knowledgeBaseMapper.updateById(kb);
    }

    private Integer vectorizeAndStore(Long kbId, String content) {
        // 1. 文本分块
        List<Document> chunks = textSplitter.apply(List.of(new Document(content)));
        log.info("文本分块完成: kbId={}, chunks={}", kbId, chunks.size());

        // 2. 写入 kb_id metadata
        for (Document chunk : chunks) {
            chunk.getMetadata().put(METADATA_KB_ID, kbId.toString());
        }

        // 3. 分批向量化并存储（DashScope API 限制 batch size <= 10）
        int totalChunks = chunks.size();
        int batchCount = (totalChunks + MAX_BATCH_SIZE - 1) / MAX_BATCH_SIZE;
        for (int i = 0; i < batchCount; i++) {
            int start = i * MAX_BATCH_SIZE;
            int end = Math.min(start + MAX_BATCH_SIZE, totalChunks);
            vectorStore.add(chunks.subList(start, end));
        }
        return totalChunks;
    }

    /** 提取文件扩展名（小写，不含点号） */
    private String extensionOf(String filename) {
        int index = filename.lastIndexOf('.');
        return index == -1 || index == filename.length() - 1
                ? null
                : filename.substring(index + 1).toLowerCase(Locale.ROOT);
    }

    /** 提取文件名主干（去掉扩展名） */
    private String stemOf(String filename) {
        int index = filename.lastIndexOf('.');
        return index <= 0 ? filename : filename.substring(0, index);
    }

    /** 查询知识库列表（按上传时间倒序） */
    public List<KnowledgeBaseVO> listKnowledgeBases() {
        Long userId = SecurityUtil.getCurrentUserId();
        List<KnowledgeBase> list = lambdaQuery()
                .eq(KnowledgeBase::getUserId, userId)
                .orderByDesc(KnowledgeBase::getUploadedAt)
                .list();
        return list.stream().map(this::toVO).toList();
    }

    /** 删除知识库：删除向量数据 -> 删除主记录 */
    @Transactional
    public void deleteKnowledgeBase(Long id) {
        KnowledgeBase kb = getById(id);
        if (kb == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "知识库不存在：" + id);
        }

        int vectorDeleted = jdbcTemplate.update(
                "DELETE FROM " + VECTOR_TABLE + " WHERE metadata ->> 'kb_id' = ?",
                id.toString());
        log.info("知识库删除向量完成: kbId={}, 删除向量数={}", id, vectorDeleted);

        removeById(id);
        log.info("知识库删除完成: kbId={}", id);
    }

    /** 实体转 VO：文件大小格式化为可读字符串，时间格式化为 yyyy-MM-dd HH:mm:ss */
    private KnowledgeBaseVO toVO(KnowledgeBase kb) {
        return new KnowledgeBaseVO(
                kb.getId(),
                kb.getName(),
                formatFileSize(kb.getFileSize()),
                kb.getUploadedAt() == null ? null : kb.getUploadedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),
                kb.getVectorStatus()
        );
    }

    private String formatFileSize(Long size) {
        if (size == null || size < 0) {
            return "0 B";
        }
        if (size < 1024) {
            return size + " B";
        }
        if (size < 1024L * 1024) {
            return String.format(Locale.ROOT, "%.1f KB", size / 1024.0);
        }
        if (size < 1024L * 1024 * 1024) {
            return String.format(Locale.ROOT, "%.1f MB", size / (1024.0 * 1024));
        }
        return String.format(Locale.ROOT, "%.1f GB", size / (1024.0 * 1024 * 1024));
    }
}