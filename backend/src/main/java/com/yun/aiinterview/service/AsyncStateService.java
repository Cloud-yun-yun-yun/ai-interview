package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yun.aiinterview.entity.KnowledgeBase;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.KnowledgeBaseMapper;
import com.yun.aiinterview.pojo.vo.AsyncTaskStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 知识库向量化任务的状态处理 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AsyncStateService {

    private final KnowledgeBaseMapper knowledgeBaseMapper;

    @Transactional
    public boolean vectorMarkProcessing(Long kbId){
        LambdaQueryWrapper<KnowledgeBase> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KnowledgeBase::getId, kbId).last("FOR UPDATE");
        KnowledgeBase kb = knowledgeBaseMapper.selectOne(wrapper);
        if(kb == null || kb.getVectorStatus() == AsyncTaskStatus.COMPLETED) {
            return false;
        }
        kb.setVectorStatus(AsyncTaskStatus.PROCESSING);
        kb.setVectorStatusUpdatedAt(java.time.LocalDateTime.now());
        knowledgeBaseMapper.updateById(kb);
        return true;
    }

    @Transactional
    public boolean vectorMarkCompleted(Long kbId, Integer totalChunks){
        LambdaQueryWrapper<KnowledgeBase> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KnowledgeBase::getId, kbId).last("FOR UPDATE");
        KnowledgeBase kb = knowledgeBaseMapper.selectOne(wrapper);
        if(kb == null || kb.getVectorStatus() != AsyncTaskStatus.PROCESSING) {
            return false;
        }
        kb.setVectorStatus(AsyncTaskStatus.COMPLETED);
        kb.setVectorStatusUpdatedAt(java.time.LocalDateTime.now());
        kb.setChunkCount(totalChunks);
        knowledgeBaseMapper.updateById(kb);
        return true;
    }

    @Transactional
    public boolean vectorMarkFailed(Long kbId){
        LambdaQueryWrapper<KnowledgeBase> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KnowledgeBase::getId, kbId).last("FOR UPDATE");
        KnowledgeBase kb = knowledgeBaseMapper.selectOne(wrapper);
        if(kb == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "知识库不存在: kbId=" + kbId);
        }
        if(kb.getVectorStatus() == AsyncTaskStatus.COMPLETED){
            log.info("知识库向量化任务已成功处理，无需变更为失败");
            return false;
        }
        kb.setVectorStatus(AsyncTaskStatus.FAILED);
        kb.setVectorStatusUpdatedAt(java.time.LocalDateTime.now());
        knowledgeBaseMapper.updateById(kb);
        return true;
    }
}
