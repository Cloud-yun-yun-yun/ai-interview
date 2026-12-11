package com.yun.aiinterview.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SaveRagMessageDTO {

    /** 消息角色：user / assistant */
    @NotBlank(message = "role 不能为空")
    private String role;

    @NotBlank(message = "content 不能为空")
    private String content;
}
