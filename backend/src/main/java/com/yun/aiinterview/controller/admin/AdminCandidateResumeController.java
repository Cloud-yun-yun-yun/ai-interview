package com.yun.aiinterview.controller.admin;

import com.yun.aiinterview.pojo.vo.CandidateResumeVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.CandidateResumeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 管理端：候选人简历上传与简历库。
 */
@RestController
@RequestMapping("/api/admin/resume")
@Slf4j
@RequiredArgsConstructor
public class AdminCandidateResumeController {

    private final CandidateResumeService candidateResumeService;

    @PostMapping("/upload")
    public Result<CandidateResumeVO> upload(@RequestParam("file") MultipartFile file) {
        return Result.success(candidateResumeService.upload(file));
    }

    @GetMapping("/list")
    public Result<List<CandidateResumeVO>> list() {
        return Result.success(candidateResumeService.list());
    }
}