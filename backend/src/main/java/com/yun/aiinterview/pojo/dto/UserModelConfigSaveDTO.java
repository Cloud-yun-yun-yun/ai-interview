package com.yun.aiinterview.pojo.dto;

import lombok.Data;

/**
 * 保存用户端模型配置：apiKey 留空表示沿用已保存的 Key（仅更新空间 ID / 模型 / 音色）。
 */
@Data
public class UserModelConfigSaveDTO {

    /** 阿里云百炼 API Key，新建时必填，更新时可留空 */
    private String apiKey;

    /** 百炼业务空间 ID，形如 ws-xxxxxxxx */
    private String workspaceId;

    /** 文本对话模型，可选 qwen3.7-flash / qwen3.7-max */
    private String chatModel;

    /** 面试音色 */
    private String voice;
}