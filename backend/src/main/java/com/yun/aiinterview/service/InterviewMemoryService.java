package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yun.aiinterview.utils.SecurityUtil;
import com.yun.aiinterview.entity.InterviewMemory;
import com.yun.aiinterview.entity.VoiceInterviewSession;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.InterviewMemoryMapper;
import com.yun.aiinterview.mapper.VoiceInterviewSessionMapper;
import com.yun.aiinterview.pojo.dto.MemorySaveDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 面试记忆服务：
 * 1. 面试结束时批量保存 AI 问过的完整问题（校验会话归属当前用户）；
 * 2. 编排新面试提示词时，按当前用户 + 同方向查最近若干条历史问题，供模型避免重复。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class InterviewMemoryService {

    /** 注入提示词的历史问题条数上限，防止提示词无限膨胀 */
    public static final int MEMORY_LIMIT = 30;
    /** 单条问题最大长度，超长截断，避免脏数据撑爆提示词 */
    private static final int MAX_CONTENT_LENGTH = 500;

    private final InterviewMemoryMapper memoryMapper;
    private final VoiceInterviewSessionMapper sessionMapper;

    /** 面试结束上报：校验会话归属后批量入库 */
    public int save(MemorySaveDTO dto) {
        if (dto == null || dto.getMessages() == null || dto.getMessages().isEmpty()) {
            return 0;
        }
        Long userId = SecurityUtil.getCurrentUserId();
        // 校验会话归属，防止把记忆写到他人名下
        VoiceInterviewSession session = sessionMapper.selectOne(
                new LambdaQueryWrapper<VoiceInterviewSession>()
                        .eq(VoiceInterviewSession::getSessionId, dto.getSessionId())
                        .eq(VoiceInterviewSession::getUserId, userId));
        if (session == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "面试会话不存在或无权访问：" + dto.getSessionId());
        }

        String directionId = dto.getDirectionId() == null || dto.getDirectionId().isBlank()
                ? session.getDirectionId()
                : dto.getDirectionId();

        int saved = 0;
        for (String content : dto.getMessages()) {
            if (content == null) continue;
            String text = content.trim();
            if (text.isEmpty()) continue;
            if (text.length() > MAX_CONTENT_LENGTH) {
                text = text.substring(0, MAX_CONTENT_LENGTH);
            }
            memoryMapper.insert(InterviewMemory.builder()
                    .userId(userId)
                    .sessionId(dto.getSessionId())
                    .directionId(directionId)
                    .content(text)
                    .createTime(LocalDateTime.now())
                    .build());
            saved++;
        }
        log.info("面试记忆已保存：sessionId={}, direction={}, count={}", dto.getSessionId(), directionId, saved);
        return saved;
    }

    /**
     * 查当前用户在指定方向下的历史提问（最近 MEMORY_LIMIT 条，按时间正序返回）。
     * 结果用于拼进提示词，时间正序让模型看到由旧到新的提问脉络。
     */
    public List<String> findRecent(String directionId) {
        Long userId = SecurityUtil.getCurrentUserId();
        List<InterviewMemory> rows = memoryMapper.selectList(
                new LambdaQueryWrapper<InterviewMemory>()
                        .eq(InterviewMemory::getUserId, userId)
                        .eq(InterviewMemory::getDirectionId, directionId)
                        .orderByDesc(InterviewMemory::getCreateTime)
                        .last("LIMIT " + MEMORY_LIMIT));
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        List<String> result = new java.util.ArrayList<>(rows.size());
        for (int i = rows.size() - 1; i >= 0; i--) {
            String text = rows.get(i).getContent();
            if (text != null && !text.isBlank()) {
                result.add(text.trim());
            }
        }
        return result;
    }
}