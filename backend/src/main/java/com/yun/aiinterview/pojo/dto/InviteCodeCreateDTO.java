package com.yun.aiinterview.pojo.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理端生成邀请码：不绑人也不绑配置，只定它自己的属性（有效期、备注）。
 * 发给谁由约面「发送邀请码」决定，那个动作会占用这个码。
 */
@Data
public class InviteCodeCreateDTO {

    /** 有效期截止时间，空表示长期有效 */
    private LocalDateTime expireAt;

    @Size(max = 255, message = "备注最多 255 个字符")
    private String remark;
}