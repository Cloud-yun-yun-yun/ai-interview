package com.yun.aiinterview.pojo.vo;

import java.time.LocalDateTime;

/** 自助面试简历列表项（展示前先看有没有文字，正文点开再用详情接口取） */
public record SelfInterviewResumeItemVO(
        Long id,
        String name,
        Integer textLength,
        LocalDateTime updateTime
) {
}