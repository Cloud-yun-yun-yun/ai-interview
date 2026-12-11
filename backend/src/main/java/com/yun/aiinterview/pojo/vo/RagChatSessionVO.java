package com.yun.aiinterview.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RagChatSessionVO {

    private String sessionId;
    private String sessionName;
    private Long kbId;
    /** 会话关联的知识库名称，未关联时为空 */
    private String kbName;
    private String createTime;
    private String updateTime;
}
