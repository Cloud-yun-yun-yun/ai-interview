package com.yun.aiinterview.pojo.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 管理端登录入参。
 */
public record AdminLoginDTO(
        @NotBlank(message = "请输入账号") String username,
        @NotBlank(message = "请输入密码") String password
) {
}