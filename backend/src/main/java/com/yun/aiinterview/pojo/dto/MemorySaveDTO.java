package com.yun.aiinterview.pojo.dto;

import lombok.Data;

import java.util.List;

/**
 * 面试结束上报 AI 历史提问。
 * userId 由服务端从登录态取，前端不传，防止越权写入他人记忆。
 */
@Data
public class MemorySaveDTO {
    /** 来源会话 id（校验归属当前用户） */
    private String sessionId;
    /** 面试方向 id */
    private String directionId;
    /** AI 问过的完整问题列表 */
    private List<String> messages;
}
