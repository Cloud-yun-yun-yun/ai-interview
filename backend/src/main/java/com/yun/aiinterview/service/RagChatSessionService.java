package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yun.aiinterview.utils.SecurityUtil;
import com.yun.aiinterview.entity.KnowledgeBase;
import com.yun.aiinterview.entity.RagChatMessage;
import com.yun.aiinterview.entity.RagChatSession;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.KnowledgeBaseMapper;
import com.yun.aiinterview.mapper.RagChatMessageMapper;
import com.yun.aiinterview.mapper.RagChatSessionMapper;
import com.yun.aiinterview.pojo.vo.RagChatMessageVO;
import com.yun.aiinterview.pojo.vo.RagChatSessionVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

/**
 * 知识库对话会话服务：会话 CRUD + 消息记忆 + 归属校验。
 * 借鉴参考项目的工程实践：写操作统一 @Transactional 保证异常回滚，
 * 所有读写先校验 user_id 归属，避免越权访问他人会话。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class RagChatSessionService extends ServiceImpl<RagChatSessionMapper, RagChatSession> {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 传给大模型的近期历史条数上限 */
    private static final int HISTORY_LIMIT = 10;
    /** 会话自动标题截取长度 */
    private static final int TITLE_MAX_LEN = 20;

    private final RagChatMessageMapper messageMapper;
    private final KnowledgeBaseMapper knowledgeBaseMapper;

    /** 创建会话 */
    @Transactional
    public RagChatSessionVO createSession(Long kbId, String sessionName) {
        String title = (sessionName == null || sessionName.isBlank()) ? "新对话" : sessionName;
        RagChatSession session = RagChatSession.builder()
                .userId(SecurityUtil.getCurrentUserId())
                .kbId(kbId)
                .sessionName(title)
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .build();
        save(session);
        log.info("创建知识库对话会话: sessionId={}, kbId={}", session.getSessionId(), kbId);
        return toVO(session);
    }

    /** 会话列表（按最后消息时间倒序） */
    public List<RagChatSessionVO> listSessions() {
        return lambdaQuery()
                .eq(RagChatSession::getUserId, SecurityUtil.getCurrentUserId())
                .orderByDesc(RagChatSession::getUpdateTime)
                .list()
                .stream()
                .map(this::toVO)
                .toList();
    }

    /** 会话详情（含消息历史） */
    public RagChatSessionVO getSessionDetail(String sessionId) {
        return toVO(getSession(sessionId));
    }

    /** 会话消息历史 */
    public List<RagChatMessageVO> listMessages(String sessionId) {
        getSession(sessionId);
        return messageMapper.selectList(
                        new LambdaQueryWrapper<RagChatMessage>()
                                .eq(RagChatMessage::getSessionId, sessionId)
                                .orderByAsc(RagChatMessage::getId))
                .stream()
                .map(this::toMessageVO)
                .toList();
    }

    /** 重命名会话 */
    @Transactional
    public void updateSessionName(String sessionId, String sessionName) {
        RagChatSession session = getSession(sessionId);
        session.setSessionName(sessionName);
        session.setUpdateTime(LocalDateTime.now());
        updateById(session);
    }

    /** 切换会话关联的知识库 */
    @Transactional
    public void updateSessionKb(String sessionId, Long kbId) {
        RagChatSession session = getSession(sessionId);
        session.setKbId(kbId);
        session.setUpdateTime(LocalDateTime.now());
        updateById(session);
    }

    /** 删除会话：先删消息再删会话，事务保证一致性 */
    @Transactional
    public void deleteSession(String sessionId) {
        getSession(sessionId);
        messageMapper.delete(new LambdaQueryWrapper<RagChatMessage>()
                .eq(RagChatMessage::getSessionId, sessionId));
        removeById(sessionId);
        log.info("删除知识库对话会话: sessionId={}", sessionId);
    }

    /**
     * 保存一条消息。前端在发出用户消息、以及流式生成完成后分别回传落库。
     * 首条用户消息自动生成会话标题。
     */
    @Transactional
    public void saveMessage(String sessionId, String role, String content) {
        RagChatSession session = getSession(sessionId);
        RagChatMessage message = RagChatMessage.builder()
                .sessionId(sessionId)
                .role(role)
                .content(content)
                .createTime(LocalDateTime.now())
                .build();
        messageMapper.insert(message);
        session.setUpdateTime(LocalDateTime.now());
        if ("user".equals(role) && "新对话".equals(session.getSessionName()) && content != null) {
            String title = content.replaceAll("\\s+", " ");
            session.setSessionName(title.length() > TITLE_MAX_LEN
                    ? title.substring(0, TITLE_MAX_LEN) + "…" : title);
        }
        updateById(session);
    }

    /** 读取近期历史消息（正序），供 RAG 上下文组装；由调用方校验归属 */
    public List<RagChatMessage> listRecentMessages(String sessionId) {
        return messageMapper.selectList(
                        new LambdaQueryWrapper<RagChatMessage>()
                                .eq(RagChatMessage::getSessionId, sessionId)
                                .orderByDesc(RagChatMessage::getId)
                                .last("LIMIT " + HISTORY_LIMIT))
                .stream()
                .sorted(Comparator.comparing(RagChatMessage::getId))
                .toList();
    }

    /** 校验会话归属，越权直接 404 */
    public RagChatSession getSession(String sessionId) {
        RagChatSession session = getById(sessionId);
        if (session == null || !session.getUserId().equals(SecurityUtil.getCurrentUserId())) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "会话不存在");
        }
        return session;
    }

    private RagChatSessionVO toVO(RagChatSession session) {
        String kbName = null;
        if (session.getKbId() != null) {
            KnowledgeBase kb = knowledgeBaseMapper.selectById(session.getKbId());
            if (kb != null) {
                kbName = kb.getName();
            }
        }
        return RagChatSessionVO.builder()
                .sessionId(session.getSessionId())
                .sessionName(session.getSessionName())
                .kbId(session.getKbId())
                .kbName(kbName)
                .createTime(fmt(session.getCreateTime()))
                .updateTime(fmt(session.getUpdateTime()))
                .build();
    }

    private RagChatMessageVO toMessageVO(RagChatMessage message) {
        return RagChatMessageVO.builder()
                .id(message.getId())
                .role(message.getRole())
                .content(message.getContent())
                .createTime(fmt(message.getCreateTime()))
                .build();
    }

    private String fmt(LocalDateTime time) {
        return time == null ? null : time.format(FMT);
    }
}