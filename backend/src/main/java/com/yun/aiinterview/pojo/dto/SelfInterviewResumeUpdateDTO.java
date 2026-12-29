package com.yun.aiinterview.pojo.dto;

import lombok.Data;

/** 编辑自助面试简历：可改名称与解析后的文字 */
@Data
public class SelfInterviewResumeUpdateDTO {

    /** 简历名称，留空则不改 */
    private String name;

    /** 简历正文，必填 */
    private String content;
}