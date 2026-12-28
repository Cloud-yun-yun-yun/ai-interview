package com.yun.aiinterview.pojo.dto;

import lombok.Data;

import java.util.List;

/**
 * 考试结束 / 异常退出时上报本场对话记忆（文字版）：
 * role 取 AI / USER，content 为文字内容。
 */
@Data
public class ExamDialogueDTO {

    private List<Message> messages;

    @Data
    public static class Message {
        /** AI / USER */
        private String role;
        private String content;
    }
}