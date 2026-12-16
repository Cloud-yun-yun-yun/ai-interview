package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yun.aiinterview.utils.SecurityUtil;
import com.yun.aiinterview.entity.Resume;
import com.yun.aiinterview.entity.VoiceInterviewSession;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.ResumeMapper;
import com.yun.aiinterview.mapper.VoiceInterviewSessionMapper;
import com.yun.aiinterview.pojo.enums.InterviewDirection;
import com.yun.aiinterview.pojo.vo.InterviewStatsVO;
import com.yun.aiinterview.pojo.vo.VoiceSessionVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 语音面试会话服务：开始面试时登记；退出/结束时标记 FINISHED 并记录时长；
 * 提供列表、删除与首页统计。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class VoiceInterviewSessionService {

    private final VoiceInterviewSessionMapper sessionMapper;
    private final ResumeMapper resumeMapper;

    /** 开始面试：登记一条会话，返回 sessionId */
    public String create(String directionId, Long resumeId) {
        Long userId = SecurityUtil.getCurrentUserId();
        InterviewDirection direction = InterviewDirection.fromId(directionId);

        String resumeName = "";
        if (resumeId != null) {
            Resume resume = resumeMapper.selectOne(
                    new LambdaQueryWrapper<Resume>()
                            .eq(Resume::getId, resumeId)
                            .eq(Resume::getUserId, userId));
            if (resume == null) {
                throw new BusinessException(HttpStatus.NOT_FOUND, "简历不存在或无权访问：" + resumeId);
            }
            resumeName = resume.getName() == null ? "" : resume.getName();
        }

        String sessionId = UUID.randomUUID().toString().replace("-", "");
        VoiceInterviewSession session = VoiceInterviewSession.builder()
                .sessionId(sessionId)
                .userId(userId)
                .directionId(direction.getId())
                .directionName(direction.getLabel())
                .resumeId(resumeId)
                .resumeName(resumeName)
                .sessionStatus(VoiceInterviewSession.STATUS_CREATED)
                .durationSeconds(0)
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .build();
        sessionMapper.insert(session);
        log.info("语音面试会话已登记：sessionId={}, direction={}, resumeId={}", sessionId, direction.getId(), resumeId);
        return sessionId;
    }

    /** 当前用户的会话列表（按创建时间倒序） */
    public List<VoiceSessionVO> list() {
        Long userId = SecurityUtil.getCurrentUserId();
        return sessionMapper.selectList(
                        new LambdaQueryWrapper<VoiceInterviewSession>()
                                .eq(VoiceInterviewSession::getUserId, userId)
                                .orderByDesc(VoiceInterviewSession::getCreateTime))
                .stream()
                .map(this::toVO)
                .toList();
    }

    /** 结束面试：标记 FINISHED 并记录时长（秒） */
    public void finish(String sessionId, Integer durationSeconds) {
        Long userId = SecurityUtil.getCurrentUserId();
        VoiceInterviewSession session = findOwned(sessionId, userId);
        session.setSessionStatus(VoiceInterviewSession.STATUS_FINISHED);
        session.setDurationSeconds(durationSeconds == null ? 0 : Math.max(0, durationSeconds));
        session.setUpdateTime(LocalDateTime.now());
        sessionMapper.updateById(session);
    }

    /** 删除会话 */
    public void delete(String sessionId) {
        Long userId = SecurityUtil.getCurrentUserId();
        VoiceInterviewSession session = findOwned(sessionId, userId);
        sessionMapper.deleteById(session.getId());
    }

    /** 首页统计：总次数 + 近七次次数 */
    public InterviewStatsVO stats() {
        Long userId = SecurityUtil.getCurrentUserId();
        Long total = sessionMapper.selectCount(
                new LambdaQueryWrapper<VoiceInterviewSession>()
                        .eq(VoiceInterviewSession::getUserId, userId));
        LocalDateTime sevenDaysAgo = LocalDateTime.now().minusDays(7);
        Long lastSevenDays = sessionMapper.selectCount(
                new LambdaQueryWrapper<VoiceInterviewSession>()
                        .eq(VoiceInterviewSession::getUserId, userId)
                        .ge(VoiceInterviewSession::getCreateTime, sevenDaysAgo));
        return new InterviewStatsVO(total == null ? 0L : total, lastSevenDays == null ? 0L : lastSevenDays);
    }

    private VoiceInterviewSession findOwned(String sessionId, Long userId) {
        VoiceInterviewSession session = sessionMapper.selectOne(
                new LambdaQueryWrapper<VoiceInterviewSession>()
                        .eq(VoiceInterviewSession::getSessionId, sessionId)
                        .eq(VoiceInterviewSession::getUserId, userId));
        if (session == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "面试会话不存在或无权访问：" + sessionId);
        }
        return session;
    }

    private VoiceSessionVO toVO(VoiceInterviewSession s) {
        String time = s.getCreateTime() == null ? "" : s.getCreateTime().toString().replace('T', ' ');
        if (time.length() > 19) time = time.substring(0, 19);
        return new VoiceSessionVO(
                s.getSessionId(),
                s.getDirectionName(),
                s.getResumeName(),
                s.getSessionStatus(),
                s.getDurationSeconds() == null ? 0 : s.getDurationSeconds(),
                s.getResumeId(),
                time
        );
    }
}