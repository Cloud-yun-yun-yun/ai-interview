package com.yun.aiinterview.pojo.enums;

/**
 * 语音面试方向元数据：固定 id + 名称。
 * 各方向的考察大纲（固定提示词）放在 classpath:prompts/{id}.txt，运行时加载，
 * 修改提示词只需改 resource 文件，无需改代码重新编译。
 * 前端准备页的方向 id 与本枚举 id 保持一致。
 */
public enum InterviewDirection {

    FRONTEND("frontend", "前端开发工程师"),
    JAVA("java", "Java 后端开发工程师"),
    PYTHON("python", "Python 后端开发工程师"),
    FULLSTACK("fullstack", "全栈工程师"),
    GENERAL("general", "通用面试");

    private final String id;
    private final String label;

    InterviewDirection(String id, String label) {
        this.id = id;
        this.label = label;
    }

    public String getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    /** 按 id 查找方向，未知 id 回退到通用面试 */
    public static InterviewDirection fromId(String id) {
        if (id == null || id.isBlank()) return GENERAL;
        for (InterviewDirection d : values()) {
            if (d.id.equalsIgnoreCase(id.trim())) return d;
        }
        return GENERAL;
    }
}
