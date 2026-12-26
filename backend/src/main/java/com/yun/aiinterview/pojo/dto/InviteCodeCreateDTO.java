package com.yun.aiinterview.pojo.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理端生成邀请码：只绑面试配置，不绑人。
 * 使用人后续由约面「发送」时绑定，一码可多人使用。
 */
@Data
public class InviteCodeCreateDTO {

    @NotNull(message = "请选择面试配置")
    private Long voiceConfigId;

    /** 最大使用次数，空表示不限 */
    @Min(value = 1, message = "使用次数至少为 1")
    private Integer maxUses;

    /** 有效期截止时间，空表示长期有效 */
    private LocalDateTime expireAt;

    @Size(max = 255, message = "备注最多 255 个字符")
    private String remark;
}