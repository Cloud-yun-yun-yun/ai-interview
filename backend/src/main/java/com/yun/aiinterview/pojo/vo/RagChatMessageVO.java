package com.yun.aiinterview.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RagChatMessageVO {

    private Long id;
    /** user / assistant */
    private String role;
    private String content;
    private String createTime;
}
