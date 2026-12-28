package com.yun.aiinterview.pojo.dto;

import lombok.Data;

/**
 * 管理端保存全局模型配置：apiKey 留空表示不修改已保存的 Key，只更新业务空间 ID。
 */
@Data
public class ModelConfigSaveDTO {
    private String apiKey;
    private String workspaceId;
}