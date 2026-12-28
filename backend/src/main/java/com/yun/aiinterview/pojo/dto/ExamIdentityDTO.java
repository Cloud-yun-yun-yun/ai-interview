package com.yun.aiinterview.pojo.dto;

import lombok.Data;

/**
 * 候选人补全身份信息：邀请码 + 姓名 + 手机号。
 * 三样都要和库里的约面逐项核对通过，才允许查看考试信息 / 进入考试。
 */
@Data
public class ExamIdentityDTO {

    private String code;

    /** 候选人填写的姓名，需与约面登记的一致 */
    private String name;

    /** 候选人填写的手机号，需与约面登记的一致 */
    private String phone;
}