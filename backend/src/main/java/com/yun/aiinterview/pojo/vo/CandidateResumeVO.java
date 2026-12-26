package com.yun.aiinterview.pojo.vo;

import java.time.LocalDateTime;

/**
 * 候选人简历展示对象：管理端只回显基础信息，不返回正文。
 */
public record CandidateResumeVO(
        Long id,
        String name,
        Integer textLength,
        LocalDateTime createTime
) {
}