package com.yun.aiinterview.controller.admin;

import com.yun.aiinterview.pojo.vo.ModelConfigOptionVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.ModelConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端：模型配置只读接口，供考试配置的下拉框使用。
 */
@RestController
@RequestMapping("/api/admin/model-config")
@RequiredArgsConstructor
public class AdminModelConfigController {

    private final ModelConfigService modelConfigService;

    @GetMapping("/list")
    public Result<List<ModelConfigOptionVO>> list() {
        return Result.success(modelConfigService.listOptions());
    }
}