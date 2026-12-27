package com.yun.aiinterview.pojo.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 约面里「发送邀请码」：只选码，配置由码带出来。
 * 发送只是把码绑到这条约面，不限人数，也不记录使用次数。
 */
@Data
public class AppointmentSendInviteDTO {

    @NotNull(message = "请选择邀请码")
    private Long inviteCodeId;
}