package com.yun.aiinterview.pojo.vo;

/**
 * 模型连通性测试结果：ok=false 时 message 给出可读原因。
 */
public record ModelConfigTestVO(
        boolean ok,
        String message,
        Long latencyMs
) {
}