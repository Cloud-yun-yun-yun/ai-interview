package com.yun.aiinterview.controller.user;

import com.yun.aiinterview.pojo.dto.SelfInterviewResumeUpdateDTO;
import com.yun.aiinterview.pojo.vo.SelfInterviewResumeItemVO;
import com.yun.aiinterview.pojo.vo.SelfInterviewResumeVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.SelfInterviewResumeService;
import com.yun.aiinterview.service.UserModelConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 自助面试简历：上传自动解析文本入库 / 列表 / 查看正文 / 编辑正文 / 删除。
 * 归属通过 X-Client-Token 识别。
 */
@RestController
@RequestMapping("/api/user/self/resume")
@Slf4j
@RequiredArgsConstructor
public class SelfInterviewResumeController {

    private final SelfInterviewResumeService resumeService;

    @PostMapping(value = "/upload", consumes = "multipart/form-data")
    public Result<SelfInterviewResumeVO> upload(
            @RequestHeader(value = UserModelConfigService.TOKEN_HEADER, required = false) String token,
            @RequestParam("file") MultipartFile file) {
        return Result.success(resumeService.upload(token, file));
    }

    @GetMapping("/list")
    public Result<List<SelfInterviewResumeItemVO>> list(
            @RequestHeader(value = UserModelConfigService.TOKEN_HEADER, required = false) String token) {
        return Result.success(resumeService.list(token));
    }

    @GetMapping("/{id}")
    public Result<SelfInterviewResumeVO> get(
            @RequestHeader(value = UserModelConfigService.TOKEN_HEADER, required = false) String token,
            @PathVariable Long id) {
        return Result.success(resumeService.get(token, id));
    }

    @PutMapping("/{id}")
    public Result<SelfInterviewResumeVO> update(
            @RequestHeader(value = UserModelConfigService.TOKEN_HEADER, required = false) String token,
            @PathVariable Long id,
            @RequestBody SelfInterviewResumeUpdateDTO dto) {
        return Result.success(resumeService.update(token, id, dto));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(
            @RequestHeader(value = UserModelConfigService.TOKEN_HEADER, required = false) String token,
            @PathVariable Long id) {
        resumeService.delete(token, id);
        return Result.success();
    }
}