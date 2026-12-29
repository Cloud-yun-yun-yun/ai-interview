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
 * 用户端模型配置：无登录体系，access_token 作为浏览器里的匿名身份记忆。
 * 浏览器只保存 access_token；API Key 加密存在数据库里。
 */
@Data
@TableName("user_model_config")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserModelConfig {

    public static final String PROVIDER_ALIYUN = "aliyun";

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 浏览器 localStorage 保存的客户端凭证（随机不可猜） */
    private String accessToken;

    /** 服务商，当前固定 aliyun */
    private String provider;

    /** API Key 密文（AES-256-GCM） */
    private String apiKeyCipher;

    /** 脱敏展示 */
    private String keyMask;

    /** 百炼业务空间 ID */
    private String workspaceId;

    /** 文本对话模型 */
    private String chatModel;

    /** 默认音色 */
    private String voice;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}