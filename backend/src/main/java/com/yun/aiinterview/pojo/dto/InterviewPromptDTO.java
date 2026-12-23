package com.yun.aiinterview.pojo.dto;

import lombok.Data;

/**
 * 面试提示词编排入参：前端只传方向 id、简历 id 与自定义 JD，简历正文由后端按 id 读取。
 */
@Data
public class InterviewPromptDTO {
    /** 面试方向 id：frontend / backend / fullstack / custom */
    private String directionId;
    /** 简历 id，可为空（通用提问，不带简历） */
    private Long resumeId;
    /** 自定义 JD 文本，仅 directionId=custom 时使用 */
    private String jdText;
}