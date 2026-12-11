package com.yun.aiinterview.pojo.dto;

import lombok.Data;

@Data
public class CreateRagSessionDTO {

    /** 初始选中的知识库 ID，可为空 */
    private Long kbId;

    /** 会话名称，为空时默认「新对话」 */
    private String sessionName;
}
