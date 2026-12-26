package com.yun.aiinterview.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 管理端账号：与企业端（interview-admin）登录绑定，和用户端 sys_user 隔离。
 */
@Data
@TableName("admin_user")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminUser {

    /** 可用 */
    public static final String STATUS_ACTIVE = "ACTIVE";
    /** 停用，无法登录 */
    public static final String STATUS_DISABLED = "DISABLED";

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    /** BCrypt 哈希 */
    private String password;

    private String nickname;

    /** ACTIVE / DISABLED */
    private String status;

    private LocalDateTime lastLoginTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}