package com.yun.aiinterview.controller.admin;

import com.yun.aiinterview.pojo.dto.ExamConfigCreateDTO;
import com.yun.aiinterview.pojo.vo.ExamConfigVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.ExamConfigService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 管理端：语音面试配置的列表与新增。
 */
@RestController
@RequestMapping("/api/admin/exam-config")
@Slf4j
@RequiredArgsConstructor
public class AdminExamConfigController {

    private final ExamConfigService examConfigService;

    @GetMapping("/list")
    public Result<List<ExamConfigVO>> list() {
        return Result.success(examConfigService.list());
    }

    @PostMapping("/create")
    public Result<Long> create(@Valid @RequestBody ExamConfigCreateDTO dto) {
        return Result.success(examConfigService.create(dto));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        examConfigService.delete(id);
        return Result.success();
    }
}