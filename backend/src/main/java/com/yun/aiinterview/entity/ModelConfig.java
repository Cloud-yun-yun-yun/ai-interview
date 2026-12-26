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
 * 模型配置：管理端「API Key 配置」页维护。
 * 当前只接阿里云百炼，provider 固定 aliyun，模型固定 Qwen3.8-Omni-Flash-Realtime，
 * 所以这里只存 Key 与业务空间 ID；Key 落库前用 AES-256-GCM 加密。
 */
@Data
@TableName("model_config")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ModelConfig {

    public static final String PROVIDER_ALIYUN = "aliyun";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_DISABLED = "DISABLED";

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 服务商，当前固定 aliyun */
    private String provider;

    /** API Key 密文：v1:base64(iv):base64(cipher) */
    private String apiKeyCipher;

    /** 脱敏展示：sk-****3f2a */
    private String keyMask;

    /** 百炼业务空间 ID（ws- 开头） */
    private String workspaceId;

    /** ACTIVE / DISABLED */
    private String status;

    /** 是否默认配置，同一 provider 只允许一个 */
    private Boolean isDefault;

    private LocalDateTime lastUsedAt;

    /** 创建人（逻辑外键 → admin_user.id） */
    private Long createBy;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}