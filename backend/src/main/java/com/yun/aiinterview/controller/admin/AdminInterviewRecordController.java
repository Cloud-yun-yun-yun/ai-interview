package com.yun.aiinterview.controller.admin;

import com.yun.aiinterview.pojo.vo.ExamRecordingVO;
import com.yun.aiinterview.pojo.vo.InterviewRecordVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.InterviewRecordService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端：面试记录（企业端正式考试）。
 */
@RestController
@RequestMapping("/api/admin/interview-record")
@Slf4j
@RequiredArgsConstructor
public class AdminInterviewRecordController {

    private final InterviewRecordService interviewRecordService;

    @GetMapping("/list")
    public Result<List<InterviewRecordVO>> list() {
        return Result.success(interviewRecordService.list());
    }

    /** 获取单场面试录像的临时播放地址（MinIO 预签名 GET，1 小时有效） */
    @GetMapping("/{sessionId}/recording")
    public Result<ExamRecordingVO> recording(@PathVariable String sessionId) {
        return Result.success(interviewRecordService.recording(sessionId));
    }

    /** 删除面试记录：连带删除本场录像、对话记忆与个人记忆（约面记录保留） */
    @DeleteMapping("/{sessionId}")
    public Result<Void> delete(@PathVariable String sessionId) {
        interviewRecordService.delete(sessionId);
        return Result.success();
    }
}