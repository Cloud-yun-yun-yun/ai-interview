package com.yun.aiinterview.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 约面：一条记录 = 一个人一次面试的计划单。
 * 不存「面试官 / 面试形式」这类冗余字段：AI 面试没有面试官，形式由挂的配置决定。
 * 配置挂在这里而不是邀请码上：一次面试一套参数，天然唯一。
 * 邀请码是这单的凭证，一码一人，反向记录在 invite_code.appointment_id（码那边单向指向约面）。
 */
@Data
@TableName("appointment")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Appointment {

    /** 待确认：刚建好，还没发码 */
    public static final String STATUS_PENDING = "PENDING";
    /** 已约面：已发出邀请码，等候选人开考 */
    public static final String STATUS_CONFIRMED = "CONFIRMED";
    /** 已完成：候选人考完 */
    public static final String STATUS_COMPLETED = "COMPLETED";
    /** 已取消 */
    public static final String STATUS_CANCELLED = "CANCELLED";

    @TableId(type = IdType.AUTO)
    private Long id;

    private String candidateName;

    private String candidatePhone;

    /** 面试配置 id（方向/音色/时长/模型） */
    private Long voiceConfigId;

    /** 候选人简历 id，可空 */
    private Long resumeId;

    /** 预约面试时间，可空（不排期也发码） */
    private LocalDateTime interviewTime;

    /** PENDING / CONFIRMED / COMPLETED / CANCELLED */
    private String status;

    private String remark;

    /** 创建人（逻辑外键 → admin_user.id） */
    private Long createBy;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}