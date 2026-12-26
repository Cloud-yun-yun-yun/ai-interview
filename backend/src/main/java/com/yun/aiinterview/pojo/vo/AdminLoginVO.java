package com.yun.aiinterview.pojo.vo;

/**
 * 管理端登录结果：token 放 Authorization: Bearer，其余给前端展示用。
 */
public record AdminLoginVO(
        String token,
        Long adminId,
        String username,
        String nickname
) {
}