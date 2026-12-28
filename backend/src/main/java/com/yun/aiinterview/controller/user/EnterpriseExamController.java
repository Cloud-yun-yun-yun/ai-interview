package com.yun.aiinterview.controller.user;

import com.yun.aiinterview.pojo.dto.ExamCodeDTO;
import com.yun.aiinterview.pojo.dto.ExamDialogueDTO;
import com.yun.aiinterview.pojo.dto.ExamIdentityDTO;
import com.yun.aiinterview.pojo.vo.ExamInfoVO;
import com.yun.aiinterview.pojo.vo.ExamInviteCheckVO;
import com.yun.aiinterview.pojo.vo.ExamSessionVO;
import com.yun.aiinterview.pojo.vo.ExamVoiceVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.EnterpriseExamService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 用户端：企业邀约面试（候选人入口）。
 * 三步走：校验邀请码 -> 姓名/手机号核验并展示约面信息 -> 登记考试会话进入考试页。
 */
@RestController
@RequestMapping("/api/user/exam")
@Slf4j
@RequiredArgsConstructor
public class EnterpriseExamController {

    private final EnterpriseExamService enterpriseExamService;

    /** 第一步：校验邀请码是否有效（存在 / 启用 / 未过期 / 已分配约面） */
    @PostMapping("/invite/check")
    public Result<ExamInviteCheckVO> checkInvite(@RequestBody ExamCodeDTO dto) {
        return Result.success(enterpriseExamService.checkInvite(dto));
    }

    /** 第二步：补全姓名 + 手机号核验身份，通过后返回约面信息 */
    @PostMapping("/invite/verify")
    public Result<ExamInfoVO> verifyIdentity(@RequestBody ExamIdentityDTO dto) {
        return Result.success(enterpriseExamService.verifyIdentity(dto));
    }

    /** 第三步：点击「进入面试」，登记正式考试并返回 sessionId */
    @PostMapping("/session/start")
    public Result<ExamSessionVO> startSession(@RequestBody ExamIdentityDTO dto) {
        return Result.success(enterpriseExamService.startSession(dto));
    }

    /** 考试页加载 / 刷新：按 sessionId 取考试配置与提示词 */
    @GetMapping("/session/{sessionId}")
    public Result<ExamSessionVO> getSession(@PathVariable String sessionId) {
        return Result.success(enterpriseExamService.getSession(sessionId));
    }

    /** 点击开始面试：开始计时（CREATED -> IN_PROGRESS） */
    @PostMapping("/session/{sessionId}/begin")
    public Result<ExamSessionVO> beginSession(@PathVariable String sessionId) {
        return Result.success(enterpriseExamService.beginSession(sessionId));
    }

    /** 结束面试：写入实际用时与结束时间，约面转已完成 */
    @PostMapping("/session/{sessionId}/finish")
    public Result<Void> finishSession(@PathVariable String sessionId) {
        enterpriseExamService.finishSession(sessionId);
        return Result.success();
    }

    /** 上传本场面试录像（webm）到 MinIO，归档到面试记录 */
    @PostMapping(value = "/session/{sessionId}/recording", consumes = "multipart/form-data")
    public Result<Void> uploadRecording(@PathVariable String sessionId,
                                        @RequestPart("file") MultipartFile file) {
        enterpriseExamService.uploadRecording(sessionId, file);
        return Result.success();
    }

    /** 提交本场对话记忆（AI 提问 + 候选人回答文字版），落库 interview_dialogue */
    @PostMapping("/session/{sessionId}/dialogues")
    public Result<Integer> saveDialogues(@PathVariable String sessionId,
                                         @RequestBody ExamDialogueDTO dto) {
        return Result.success(enterpriseExamService.saveDialogues(sessionId, dto));
    }

    /** 获取本场考试语音模型凭据（服务端按约面配置解密下发，候选人浏览器不保存 API Key） */
    @GetMapping("/session/{sessionId}/voice")
    public Result<ExamVoiceVO> voiceCredentials(@PathVariable String sessionId) {
        return Result.success(enterpriseExamService.voiceCredentials(sessionId));
    }
}