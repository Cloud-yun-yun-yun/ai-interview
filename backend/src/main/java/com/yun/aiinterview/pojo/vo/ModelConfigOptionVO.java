package com.yun.aiinterview.pojo.vo;

/**
 * 模型配置下拉项：只暴露 id 与脱敏标签，不返回任何 Key 信息。
 */
public record ModelConfigOptionVO(
        Long id,
        String label,
        Boolean isDefault
) {
}