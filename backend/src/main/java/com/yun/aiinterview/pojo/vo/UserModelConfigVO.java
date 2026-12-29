package com.yun.aiinterview.pojo.vo;

/**
 * 用户端模型配置回显：token 用于浏览器登录记忆；当前阶段会把 apiKey 回显给持有 token 的客户端，
 * 以便前端直接发起语音面试；后续可进一步收口为服务端注入。
 */
public record UserModelConfigVO(
        String token,
        String apiKey,
        String keyMask,
        String workspaceId,
        String chatModel,
        String voice
) {
}