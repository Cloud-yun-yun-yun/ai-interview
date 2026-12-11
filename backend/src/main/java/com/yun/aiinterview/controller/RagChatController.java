package com.yun.aiinterview.controller;

import com.yun.aiinterview.pojo.dto.CreateRagSessionDTO;
import com.yun.aiinterview.pojo.dto.RagContextRequest;
import com.yun.aiinterview.pojo.dto.SaveRagMessageDTO;
import com.yun.aiinterview.pojo.vo.RagChatMessageVO;
import com.yun.aiinterview.pojo.vo.RagChatSessionVO;
import com.yun.aiinterview.pojo.vo.RagContextVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.RagChatSessionService;
import com.yun.aiinterview.service.RagQueryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 知识库对话接口。
 * AI 推理由前端用用户自己的 Key 直连阿里云，本控制器只管会话、记忆与 RAG 上下文。
 */
@RestController
@RequestMapping("/api/rag")
@RequiredArgsConstructor
public class RagChatController {

    private final RagChatSessionService sessionService;
    private final RagQueryService ragQueryService;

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

    @PutMapping("/sessions/{sessionId}/kb")
    public Result<Void> updateSessionKb(@PathVariable String sessionId,
                                        @RequestParam(required = false) Long kbId) {
        sessionService.updateSessionKb(sessionId, kbId);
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

    @PostMapping("/sessions/{sessionId}/messages")
    public Result<Void> saveMessage(@PathVariable String sessionId,
                                    @Valid @RequestBody SaveRagMessageDTO dto) {
        sessionService.saveMessage(sessionId, dto.getRole(), dto.getContent());
        return Result.success();
    }

    /** 组装 RAG 上下文（检索片段 + 历史记忆），前端拿 messages 直连阿里云 */
    @PostMapping("/context")
    public Result<RagContextVO> buildContext(@Valid @RequestBody RagContextRequest request) {
        return Result.success(ragQueryService.buildContext(request));
    }
}
