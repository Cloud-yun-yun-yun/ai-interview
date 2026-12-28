package com.yun.aiinterview.pojo.dto;

import lombok.Data;

/**
 * 候选人输入邀请码：只传一个码，后端归一化后去库里校验。
 */
@Data
public class ExamCodeDTO {

    /** 用户输入的邀请码，允许带分隔符/小写/形近字符，由后端统一归一化 */
    private String code;
}