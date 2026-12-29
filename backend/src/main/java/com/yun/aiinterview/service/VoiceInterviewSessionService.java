package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yun.aiinterview.entity.SelfInterviewResume;
import com.yun.aiinterview.entity.VoiceInterviewSession;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.SelfInterviewResumeMapper;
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
 * 语音面试会话服务：开始面试时登记；退出/结束时标记 FINISHED。
 * 用户端已去掉登录，session.userId 对自助面试来说存的是用户端模型配置 id（clientId）。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class VoiceInterviewSessionService {

    private final VoiceInterviewSessionMapper sessionMapper;
    private final SelfInterviewResumeMapper selfResumeMapper;

    /** 开始面试：登记一条会话，返回 sessionId */
    public String create(Long clientId, String directionId, Long resumeId) {
        InterviewDirection direction = InterviewDirection.fromId(directionId);

        String resumeName = "";
        if (resumeId != null) {
            SelfInterviewResume resume = selfResumeMapper.selectOne(
                    new LambdaQueryWrapper<SelfInterviewResume>()
                            .eq(SelfInterviewResume::getId, resumeId)
                            .eq(SelfInterviewResume::getClientId, clientId));
            if (resume == null) {
                throw new BusinessException(HttpStatus.NOT_FOUND, "简历不存在或无权访问：" + resumeId);
            }
            resumeName = resume.getName() == null ? "" : resume.getName();
        }

        String sessionId = UUID.randomUUID().toString().replace("-", "");
        VoiceInterviewSession session = VoiceInterviewSession.builder()
                .sessionId(sessionId)
                .userId(clientId)
                .directionId(direction.getId())
                .directionName(direction.getLabel())
                .resumeId(resumeId)
                .resumeName(resumeName)
                .sessionStatus(VoiceInterviewSession.STATUS_CREATED)
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .build();
        sessionMapper.insert(session);
        log.info("语音面试会话已登记：sessionId={}, clientId={}, direction={}, resumeId={}",
                sessionId, clientId, direction.getId(), resumeId);
        return sessionId;
    }

    /** 当前客户端身份的会话列表（按创建时间倒序） */
    public List<VoiceSessionVO> list(Long clientId) {
        return sessionMapper.selectList(
                        new LambdaQueryWrapper<VoiceInterviewSession>()
                                .eq(VoiceInterviewSession::getUserId, clientId)
                                .orderByDesc(VoiceInterviewSession::getCreateTime))
                .stream()
                .map(this::toVO)
                .toList();
    }

    /** 结束面试：标记 FINISHED */
    public void finish(Long clientId, String sessionId) {
        VoiceInterviewSession session = findOwned(sessionId, clientId);
        session.setSessionStatus(VoiceInterviewSession.STATUS_FINISHED);
        session.setUpdateTime(LocalDateTime.now());
        sessionMapper.updateById(session);
    }

    /** 删除会话 */
    public void delete(Long clientId, String sessionId) {
        VoiceInterviewSession session = findOwned(sessionId, clientId);
        sessionMapper.deleteById(session.getId());
    }

    /** 页面统计：总次数 + 近七天次数 */
    public InterviewStatsVO stats(Long clientId) {
        Long total = sessionMapper.selectCount(
                new LambdaQueryWrapper<VoiceInterviewSession>()
                        .eq(VoiceInterviewSession::getUserId, clientId));
        LocalDateTime sevenDaysAgo = LocalDateTime.now().minusDays(7);
        Long lastSevenDays = sessionMapper.selectCount(
                new LambdaQueryWrapper<VoiceInterviewSession>()
                        .eq(VoiceInterviewSession::getUserId, clientId)
                        .ge(VoiceInterviewSession::getCreateTime, sevenDaysAgo));
        return new InterviewStatsVO(total == null ? 0L : total, lastSevenDays == null ? 0L : lastSevenDays);
    }

    private VoiceInterviewSession findOwned(String sessionId, Long clientId) {
        VoiceInterviewSession session = sessionMapper.selectOne(
                new LambdaQueryWrapper<VoiceInterviewSession>()
                        .eq(VoiceInterviewSession::getSessionId, sessionId)
                        .eq(VoiceInterviewSession::getUserId, clientId));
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
                s.getResumeId(),
                time
        );
    }
}