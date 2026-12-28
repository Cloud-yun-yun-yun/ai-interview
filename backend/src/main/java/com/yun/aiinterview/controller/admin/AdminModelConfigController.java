package com.yun.aiinterview.controller.admin;

import com.yun.aiinterview.pojo.dto.ModelConfigSaveDTO;
import com.yun.aiinterview.pojo.dto.ModelConfigTestDTO;
import com.yun.aiinterview.pojo.vo.ModelConfigOptionVO;
import com.yun.aiinterview.pojo.vo.ModelConfigTestVO;
import com.yun.aiinterview.pojo.vo.ModelConfigVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.ModelConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端：全局模型配置（API Key 配置页）。
 * 配置落库 model_config（Key 加密、只回显尾号），页面每次进入从数据库拉取；并提供连通性测试。
 */
@RestController
@RequestMapping("/api/admin/model-config")
@RequiredArgsConstructor
public class AdminModelConfigController {

    private final ModelConfigService modelConfigService;

    /** 考试配置下拉框选项 */
    @GetMapping("/list")
    public Result<List<ModelConfigOptionVO>> list() {
        return Result.success(modelConfigService.listOptions());
    }

    /** 当前全局模型配置（只回显脱敏 Key）；未配置时 data 为 null */
    @GetMapping("/current")
    public Result<ModelConfigVO> current() {
        return Result.success(modelConfigService.current());
    }

    /** 保存全局模型配置：apiKey 留空表示不修改已保存的 Key */
    @PostMapping("/save")
    public Result<ModelConfigVO> save(@RequestBody ModelConfigSaveDTO dto) {
        return Result.success(modelConfigService.save(dto));
    }

    /** 测试连通性：对百炼实时语音做一次真实 WSS 握手；Key / 业务空间留空回退已保存配置 */
    @PostMapping("/test")
    public Result<ModelConfigTestVO> test(@RequestBody(required = false) ModelConfigTestDTO dto) {
        return Result.success(modelConfigService.testConnection(dto));
    }
}