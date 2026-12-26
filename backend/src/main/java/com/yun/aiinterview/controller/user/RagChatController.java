package com.yun.aiinterview.controller.user;

import com.yun.aiinterview.pojo.dto.CreateRagSessionDTO;
import com.yun.aiinterview.pojo.dto.RagChatStreamRequest;
import com.yun.aiinterview.pojo.vo.RagChatMessageVO;
import com.yun.aiinterview.pojo.vo.RagChatSessionVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.RagChatSessionService;
import com.yun.aiinterview.service.RagChatStreamService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * 知识库对话接口。
 * AI 推理：后端检索 + 拼提示词 + 代理调用模型（SSE 流式回推），模型配置全部由前端传入。
 */
@RestController
@RequestMapping("/api/user/rag")
@RequiredArgsConstructor
public class RagChatController {

    private final RagChatSessionService sessionService;
    private final RagChatStreamService streamService;

    @PostMapping("/sessions")
    public Result<RagChatSessionVO> createSession(@Valid @RequestBody CreateRagSessionDTO dto) {
        return Result.success(sessionService.createSession(dto.getKbId(), dto.getSessionName()));
    }

    @GetMapping("/sessions")
    public Result<List<RagChatSessionVO>> listSessions() {
        return Result.success(sessionService.listSessions());
    }

    @GetMapping("/sessions/{sessionId}")
    public Result<RagChatSessionVO> getSessionDetail(@PathVariable String sessionId) {
        return Result.success(sessionService.getSessionDetail(sessionId));
    }

    @PutMapping("/sessions/{sessionId}/name")
    public Result<Void> updateSessionName(@PathVariable String sessionId,
                                          @RequestParam String sessionName) {
        sessionService.updateSessionName(sessionId, sessionName);
        return Result.success();
    }

    @DeleteMapping("/sessions/{sessionId}")
    public Result<Void> deleteSession(@PathVariable String sessionId) {
        sessionService.deleteSession(sessionId);
        return Result.success();
    }

    @GetMapping("/sessions/{sessionId}/messages")
    public Result<List<RagChatMessageVO>> listMessages(@PathVariable String sessionId) {
        return Result.success(sessionService.listMessages(sessionId));
    }

    /**
     * 一轮问答：后端检索 + 拼提示词 + 代理调用对话模型，SSE 流式返回。
     * 请求体带 chatModel / embeddingModel，前端不落库任何模型配置。
     */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@RequestBody RagChatStreamRequest request) {
        return streamService.stream(request);
    }
}