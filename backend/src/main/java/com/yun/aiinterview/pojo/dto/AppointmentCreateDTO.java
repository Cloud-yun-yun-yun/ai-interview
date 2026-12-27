package com.yun.aiinterview.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理端新建约面的表单：一个人 · 一套配置 · 可选简历。
 * 简历在这里挂（个人数据），不在面试配置上挂（公共资产）。
 */
@Data
public class AppointmentCreateDTO {

    @NotBlank(message = "请填写候选人姓名")
    @Size(max = 50, message = "姓名最多 50 个字符")
    private String candidateName;

    @NotBlank(message = "请填写候选人手机号")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "请填写 11 位手机号")
    private String candidatePhone;

    @NotNull(message = "请选择面试配置")
    private Long voiceConfigId;

    /** 候选人简历 id，可空（不传就是通用面试，没有个人背景） */
    private Long resumeId;

    /** 预约时间，可空（先建单后约时间也行） */
    private LocalDateTime interviewTime;

    @Size(max = 255, message = "备注最多 255 个字符")
    private String remark;
}