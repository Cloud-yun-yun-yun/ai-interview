package com.yun.aiinterview.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yun.aiinterview.entity.RagChatMessage;
import com.yun.aiinterview.entity.RagChatSession;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.pojo.dto.ModelEndpointConfig;
import com.yun.aiinterview.pojo.dto.RagChatStreamRequest;
import com.yun.aiinterview.service.ai.ChatCompletionClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 知识库对话流式编排：检索 -> 拼提示词 -> 代理调用对话模型 -> SSE 回推。
 * 与 TS 版一致：模型配置与知识库都由前端按轮次传入，后端不存状态。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class RagChatStreamService {

    private final RagChatSessionService sessionService;
    private final RagQueryService ragQueryService;
    private final ChatCompletionClient chatCompletionClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 同步做完全部校验（会话归属、空问题、嵌入配置），再开虚拟线程跑流式，
     * 这样参数类错误能直接以 400 返回，而不是塞进 SSE 里。
     */
    public SseEmitter stream(RagChatStreamRequest request) {
        String question = request.getQuestion() == null ? "" : request.getQuestion().trim();
        if (question.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "问题不能为空");
        }
        if (request.getSessionId() == null || request.getSessionId().isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "会话 id 不能为空");
        }
        ModelEndpointConfig chatConfig = request.getChatModel();
        if (chatConfig == null || !chatConfig.isComplete()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "缺少聊天模型配置：请传入 chatModel（baseUrl、apiKey、model）");
        }

        RagChatSession session = sessionService.getSession(request.getSessionId());
        Long kbId = request.getKnowledgeBaseId();
        if (kbId != null && !kbId.equals(session.getKbId())) {
            sessionService.updateSessionKb(request.getSessionId(), kbId);
        }

        List<RagQueryService.Source> sources = ragQueryService.retrieve(
                question, kbId, request.getEmbeddingModel());

        List<Map<String, String>> messages = new ArrayList<>();
        // 未选择知识库 = 纯对话，不注入 RAG 提示词
        messages.add(message("system", kbId == null
                ? ragQueryService.buildGeneralSystemPrompt()
                : ragQueryService.buildSystemPrompt(sources)));
        for (RagChatMessage history : sessionService.listRecentMessages(request.getSessionId())) {
            messages.add(message(history.getRole(), history.getContent()));
        }
        messages.add(message("user", question));

        // 用户消息先落库（同时自动生成会话标题）
        sessionService.saveMessage(request.getSessionId(), "user", question);

        SseEmitter emitter = new SseEmitter(0L);
        String sessionId = request.getSessionId();
        // 虚拟线程不继承 SecurityContext，显式带过去，否则落库时拿不到当前用户
        org.springframework.security.core.context.SecurityContext securityContext =
                org.springframework.security.core.context.SecurityContextHolder.getContext();
        Thread.ofVirtual().name("rag-stream-" + sessionId).start(() -> {
            org.springframework.security.core.context.SecurityContextHolder.setContext(securityContext);
            StringBuilder answer = new StringBuilder();
            try {
                sendEvent(emitter, Map.of("type", "sources", "sources", toSourcePayload(sources)));
                chatCompletionClient.stream(chatConfig, messages, chunk -> {
                    answer.append(chunk);
                    sendEvent(emitter, Map.of("type", "delta", "content", chunk));
                });
                sendEvent(emitter, Map.of("type", "done"));
                emitter.complete();
            } catch (Exception e) {
                log.warn("知识库对话流式失败: sessionId={}, err={}", sessionId, e.getMessage());
                sendEvent(emitter, Map.of("type", "error", "message",
                        e.getMessage() == null ? "对话失败" : e.getMessage()));
                emitter.complete();
            } finally {
                String full = answer.toString().trim();
                if (!full.isEmpty()) {
                    try {
                        sessionService.saveMessage(sessionId, "assistant", full);
                    } catch (Exception e) {
                        log.warn("保存助手消息失败: sessionId={}, err={}", sessionId, e.getMessage());
                    }
                }
                org.springframework.security.core.context.SecurityContextHolder.clearContext();
            }
        });
        return emitter;
    }

    private List<Map<String, Object>> toSourcePayload(List<RagQueryService.Source> sources) {
        List<Map<String, Object>> payload = new ArrayList<>(sources.size());
        for (RagQueryService.Source source : sources) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("content", source.content());
            item.put("score", source.score());
            payload.add(item);
        }
        return payload;
    }

    private Map<String, String> message(String role, String content) {
        Map<String, String> item = new LinkedHashMap<>();
        item.put("role", role);
        item.put("content", content == null ? "" : content);
        return item;
    }

    private void sendEvent(SseEmitter emitter, Map<String, Object> payload) {
        try {
            emitter.send(SseEmitter.event().data(objectMapper.writeValueAsString(payload), MediaType.TEXT_PLAIN));
        } catch (Exception e) {
            log.debug("SSE 推送失败（前端可能已断开）: {}", e.getMessage());
        }
    }
}