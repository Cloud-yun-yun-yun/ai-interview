package com.yun.aiinterview.pojo.dto;

import lombok.Data;

/**
 * 管理端测试模型连通性：apiKey / workspaceId 不传或留空时回退到数据库里已保存的配置。
 */
@Data
public class ModelConfigTestDTO {
    private String apiKey;
    private String workspaceId;
}