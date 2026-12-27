package com.yun.aiinterview.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理端编辑约面：改人、改配置、改时间、换简历，顺手可以发/换邀请码。
 * 邀请码不传就只改资料；传了就在同一次提交里占用（一码一人）。
 */
@Data
public class AppointmentUpdateDTO {

    @NotBlank(message = "请填写候选人姓名")
    @Size(max = 50, message = "姓名最多 50 个字符")
    private String candidateName;

    @NotBlank(message = "请填写候选人手机号")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "请填写 11 位手机号")
    private String candidatePhone;

    @NotNull(message = "请选择面试配置")
    private Long voiceConfigId;

    /** 候选人简历 id，传空表示清掉简历（改成通用面试） */
    private Long resumeId;

    /** 预约时间，传空表示暂不约时间 */
    private LocalDateTime interviewTime;

    @Size(max = 255, message = "备注最多 255 个字符")
    private String remark;

    /** 要发给这条约面的邀请码；空 = 不动现有码 */
    private Long inviteCodeId;
}