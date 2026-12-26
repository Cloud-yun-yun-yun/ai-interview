package com.yun.aiinterview.controller.user;

import com.yun.aiinterview.pojo.dto.InterviewPromptDTO;
import com.yun.aiinterview.pojo.vo.InterviewPromptVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.InterviewPromptService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 面试提示词编排：前端只传方向 id 与简历 id，后端返回可直接注入全模态模型的系统提示词。
 */
@RestController
@RequestMapping("/api/user/interview")
@Slf4j
@RequiredArgsConstructor
public class InterviewPromptController {

    private final InterviewPromptService interviewPromptService;

    @PostMapping("/prompt")
    public Result<InterviewPromptVO> buildPrompt(@RequestBody InterviewPromptDTO dto) {
        return Result.success(interviewPromptService.buildInstructions(dto));
    }
}
