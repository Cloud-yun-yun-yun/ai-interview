package com.yun.aiinterview.pojo.vo;

/**
 * 企业考试语音模型凭据：由服务端按约面绑定的模型配置解密后下发，
 * 仅登录且持有有效考试会话的候选人可获取，候选人浏览器不再保存 API Key。
 */
public record ExamVoiceVO(
        String apiKey,
        String workspaceId,
        String voice
) {
}