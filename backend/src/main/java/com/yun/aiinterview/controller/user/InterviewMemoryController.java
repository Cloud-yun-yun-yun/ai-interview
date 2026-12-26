package com.yun.aiinterview.controller.user;

import com.yun.aiinterview.pojo.dto.MemorySaveDTO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.InterviewMemoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 面试记忆：面试结束时上报 AI 历史提问。
 */
@RestController
@RequestMapping("/api/user/interview/memory")
@Slf4j
@RequiredArgsConstructor
public class InterviewMemoryController {

    private final InterviewMemoryService interviewMemoryService;

    @PostMapping("/save")
    public Result<Integer> save(@RequestBody MemorySaveDTO dto) {
        return Result.success(interviewMemoryService.save(dto));
    }
}
