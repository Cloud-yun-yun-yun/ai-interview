package com.yun.aiinterview.controller;

import com.yun.aiinterview.pojo.vo.InterviewStatsVO;
import com.yun.aiinterview.pojo.vo.VoiceSessionVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.VoiceInterviewSessionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 语音面试会话：登记 / 列表 / 结束 / 删除 / 统计。
 * 前端开始面试时调 create 拿 sessionId，作为路径参数进入考试页。
 */
@RestController
@RequestMapping("/api/interview/voice")
@Slf4j
@RequiredArgsConstructor
public class VoiceInterviewController {

    private final VoiceInterviewSessionService sessionService;

    /** 开始面试：登记会话，返回 sessionId */
    @PostMapping("/session/create")
    public Result<String> create(@RequestParam(required = false) String directionId,
                                 @RequestParam(required = false) Long resumeId) {
        return Result.success(sessionService.create(directionId, resumeId));
    }

    /** 面试记录列表 */
    @GetMapping("/session/list")
    public Result<List<VoiceSessionVO>> list() {
        return Result.success(sessionService.list());
    }

    /** 结束面试：标记完成并记录时长（秒） */
    @PostMapping("/session/finish")
    public Result<Void> finish(@RequestParam String sessionId,
                               @RequestParam(required = false, defaultValue = "0") Integer durationSeconds) {
        sessionService.finish(sessionId, durationSeconds);
        return Result.success();
    }

    /** 删除会话 */
    @DeleteMapping("/session/remove")
    public Result<Void> remove(@RequestParam String sessionId) {
        sessionService.delete(sessionId);
        return Result.success();
    }

    /** 首页统计：总次数 + 近七天次数 */
    @GetMapping("/stats")
    public Result<InterviewStatsVO> stats() {
        return Result.success(sessionService.stats());
    }
}
