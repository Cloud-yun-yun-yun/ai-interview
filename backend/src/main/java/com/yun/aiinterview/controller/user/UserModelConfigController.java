package com.yun.aiinterview.controller.user;

import com.yun.aiinterview.pojo.dto.ModelConfigTestDTO;
import com.yun.aiinterview.pojo.dto.UserModelConfigSaveDTO;
import com.yun.aiinterview.pojo.vo.ModelConfigTestVO;
import com.yun.aiinterview.pojo.vo.UserModelConfigVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.UserModelConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 用户端模型配置：无登录，token 作为浏览器登录记忆。
 * GET 拉取当前配置；POST 保存（首次保存由后端生成 token 返回）。
 */
@RestController
@RequestMapping("/api/user/model-config")
@Slf4j
@RequiredArgsConstructor
public class UserModelConfigController {

    private final UserModelConfigService configService;

    @GetMapping
    public Result<UserModelConfigVO> current(
            @RequestHeader(value = UserModelConfigService.TOKEN_HEADER, required = false) String token) {
        return Result.success(configService.current(token));
    }

    @PostMapping
    public Result<UserModelConfigVO> save(
            @RequestHeader(value = UserModelConfigService.TOKEN_HEADER, required = false) String token,
            @RequestBody UserModelConfigSaveDTO dto) {
        return Result.success(configService.save(token, dto));
    }

    /** 测试连通性：Key / 业务空间留空时回退当前 token 已保存的配置，握手逻辑复用管理端服务 */
    @PostMapping("/test")
    public Result<ModelConfigTestVO> test(
            @RequestHeader(value = UserModelConfigService.TOKEN_HEADER, required = false) String token,
            @RequestBody(required = false) ModelConfigTestDTO dto) {
        return Result.success(configService.testConnection(token, dto));
    }
}