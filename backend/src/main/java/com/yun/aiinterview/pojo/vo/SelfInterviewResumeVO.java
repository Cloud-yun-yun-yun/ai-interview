package com.yun.aiinterview.pojo.vo;

import java.time.LocalDateTime;

/** 自助面试简历详情（含可查看/编辑的正文） */
public record SelfInterviewResumeVO(
        Long id,
        String name,
        String content,
        Integer textLength,
        LocalDateTime updateTime
) {
}