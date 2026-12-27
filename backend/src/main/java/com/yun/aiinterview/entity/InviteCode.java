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
 * 邀请码：一码一人。
 * 码自身只有两个属性 —— enabled（是否禁用）、expire_at（有效期）；
 * 「分配给谁」由 appointment_id + used_at 表示，非空即已被占用，不能再发给别人。
 * 考试参数（配置/简历）不在这里，全在约面上：一次面试一套参数，保证唯一。
 */
@Data
@TableName("invite_code")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InviteCode {

    /** 邀请码默认长度（Crockford Base32，去掉易混字符） */
    public static final int CODE_LENGTH = 10;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 邀请码原文：大写、不含分隔符，展示时每 4 位插入 - */
    private String code;

    /** 被哪条约面占用；非空 = 已分配给人 */
    private Long appointmentId;

    /** 分配给人的时间（发码时写入），释放后清空 */
    private LocalDateTime usedAt;

    /** 有效期截止时间，为空表示长期有效 */
    private LocalDateTime expireAt;

    /** 是否启用：false = 手动禁用，优先级高于过期与占用 */
    private Boolean enabled;

    /** 最近一次兑换时间（审计用） */
    private LocalDateTime lastUsedAt;

    /** 最近一次兑换的手机号（审计用，不做绑定） */
    private String lastUsedPhone;

    private String remark;

    /** 创建人（逻辑外键 → admin_user.id） */
    private Long createBy;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}