package com.yun.aiinterview.controller.user;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.yun.aiinterview.utils.SecurityUtil;
import com.yun.aiinterview.pojo.vo.ResumeVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.ResumeService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** 简历：轻量化，只保留上传 / 列表 / 删除 */
@RestController
@RequestMapping("/api/user/resume")
@Slf4j
@RequiredArgsConstructor
public class ResumeController {

    private final ResumeService resumeService;

    @PostMapping("/upload")
    public Result<String> upload(MultipartFile file) {
        Long userId = SecurityUtil.getCurrentUserId();
        resumeService.uploadAndParse(userId, file);
        return Result.success("上传并解析成功");
    }

    @GetMapping("/list")
    public Result<List<ResumeVO>> listResumes() {
        Long userId = SecurityUtil.getCurrentUserId();
        return Result.success(resumeService.listResumes(userId));
    }

    @DeleteMapping("/remove")
    public Result<Void> deleteResume(@RequestParam("resumeId") Long resumeId) {
        Long userId = SecurityUtil.getCurrentUserId();
        resumeService.deleteResume(resumeId, userId);
        return Result.success();
    }
}