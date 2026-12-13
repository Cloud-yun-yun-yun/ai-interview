package com.yun.aiinterview.pojo.vo;

/**
 * 后端编排好的面试系统提示词。
 *
 * @param instructions 完整系统提示词，直接作为全模态模型 session.update 的 instructions
 * @param directionName 面试方向名称（供前端展示）
 * @param resumeName 简历名称（供前端展示，未选简历时为空）
 */
public record InterviewPromptVO(
        String instructions,
        String directionName,
        String resumeName
) {
}
