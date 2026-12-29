package com.yun.aiinterview.controller.user;

import com.yun.aiinterview.pojo.dto.InterviewPromptDTO;
import com.yun.aiinterview.pojo.vo.InterviewPromptVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.InterviewPromptService;
import com.yun.aiinterview.service.UserModelConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 面试提示词编排：前端只传方向 id 与简历 id，后端按 X-Client-Token 校验归属并读取简历正文。
 */
@RestController
@RequestMapping("/api/user/interview")
@Slf4j
@RequiredArgsConstructor
public class InterviewPromptController {

    private final InterviewPromptService interviewPromptService;
    private final UserModelConfigService configService;

    @PostMapping("/prompt")
    public Result<InterviewPromptVO> buildPrompt(
            @RequestHeader(value = UserModelConfigService.TOKEN_HEADER, required = false) String token,
            @RequestBody InterviewPromptDTO dto) {
        Long clientId = configService.requireClientId(token);
        return Result.success(interviewPromptService.buildInstructions(dto, clientId));
    }
}