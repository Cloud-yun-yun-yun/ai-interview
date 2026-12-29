package com.yun.aiinterview.controller.user;

import com.yun.aiinterview.pojo.vo.InterviewStatsVO;
import com.yun.aiinterview.pojo.vo.VoiceSessionVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.UserModelConfigService;
import com.yun.aiinterview.service.VoiceInterviewSessionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 语音面试会话：登记 / 列表 / 结束 / 删除 / 统计。
 * 无登录，通过 X-Client-Token 解析用户端模型配置 id 作为归属身份。
 */
@RestController
@RequestMapping("/api/user/interview/voice")
@Slf4j
@RequiredArgsConstructor
public class VoiceInterviewController {

    private final VoiceInterviewSessionService sessionService;
    private final UserModelConfigService configService;

    @PostMapping("/session/create")
    public Result<String> create(
            @RequestHeader(value = UserModelConfigService.TOKEN_HEADER, required = false) String token,
            @RequestParam(required = false) String directionId,
            @RequestParam(required = false) Long resumeId) {
        Long clientId = configService.requireClientId(token);
        return Result.success(sessionService.create(clientId, directionId, resumeId));
    }

    @GetMapping("/session/list")
    public Result<List<VoiceSessionVO>> list(
            @RequestHeader(value = UserModelConfigService.TOKEN_HEADER, required = false) String token) {
        return Result.success(sessionService.list(configService.requireClientId(token)));
    }

    @PostMapping("/session/finish")
    public Result<Void> finish(
            @RequestHeader(value = UserModelConfigService.TOKEN_HEADER, required = false) String token,
            @RequestParam String sessionId) {
        sessionService.finish(configService.requireClientId(token), sessionId);
        return Result.success();
    }

    @DeleteMapping("/session/remove")
    public Result<Void> remove(
            @RequestHeader(value = UserModelConfigService.TOKEN_HEADER, required = false) String token,
            @RequestParam String sessionId) {
        sessionService.delete(configService.requireClientId(token), sessionId);
        return Result.success();
    }

    @GetMapping("/stats")
    public Result<InterviewStatsVO> stats(
            @RequestHeader(value = UserModelConfigService.TOKEN_HEADER, required = false) String token) {
        return Result.success(sessionService.stats(configService.requireClientId(token)));
    }
}