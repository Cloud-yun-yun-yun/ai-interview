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
 * 邀请码：一个码绑定一个语音面试配置，不绑定人，可多人使用。
 * 是否可用 = status 为 ACTIVE 且未过期且未超次数，三个条件在兑换时一次判定。
 */
@Data
@TableName("invite_code")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InviteCode {

    /** 可用 */
    public static final String STATUS_ACTIVE = "ACTIVE";
    /** 手动停用 */
    public static final String STATUS_DISABLED = "DISABLED";

    /** 邀请码默认长度（Crockford Base32，去掉易混字符） */
    public static final int CODE_LENGTH = 10;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 邀请码原文：大写、不含分隔符，展示时每 4 位插入 - */
    private String code;

    /** 绑定的语音面试配置 id */
    private Long voiceConfigId;

    /** ACTIVE / DISABLED */
    private String status;

    /** 最大使用次数，为空表示不限 */
    private Integer maxUses;

    /** 已使用次数 */
    private Integer usedCount;

    /** 有效期截止时间，为空表示长期有效 */
    private LocalDateTime expireAt;

    /** 最近一次使用时间（审计用） */
    private LocalDateTime lastUsedAt;

    /** 最近一次使用的手机号（审计用，不做绑定） */
    private String lastUsedPhone;

    private String remark;

    /** 创建人（逻辑外键 → admin_user.id） */
    private Long createBy;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}