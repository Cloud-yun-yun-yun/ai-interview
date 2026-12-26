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
 * 语音面试配置：管理端预置的考试规则，与面试会话表分离，可修改。
 * 会话创建时按 id 读取并快照，保证配置改动不影响已开始的考试。
 */
@Data
@TableName("voice_interview_config")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VoiceInterviewConfig {

    /** 默认音色，与用户端 chatConfig 保持一致 */
    public static final String DEFAULT_VOICE = "Tina";

    /** 自定义 JD 方向 id */
    public static final String DIRECTION_CUSTOM = "custom";

    /** 时长档位（分钟），与数据库 CHECK 约束保持一致 */
    public static final int[] DURATION_OPTIONS = {15, 20, 30, 45};
    public static final int DEFAULT_DURATION_MINUTES = 30;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 配置名称，管理端展示用，如「Java 后端-校招-标准场」 */
    private String configName;

    /** 面试方向 id：frontend / backend / fullstack / custom */
    private String directionId;

    /** 方向名称（冗余展示） */
    private String directionName;

    /** 自定义 JD 文本，仅 directionId=custom 时使用 */
    private String jdText;

    /** 面试官音色：Tina / Cici / Ryan / Katerina */
    private String voice;

    /** 使用的模型配置（逻辑外键 → model_config.id），为空表示用默认配置 */
    private Long modelConfigId;

    /** 考试时长（分钟），固定档位 15 / 20 / 30 / 45 */
    private Integer durationMinutes;

    /** 版本号，每次修改 +1，供会话快照追溯 */
    private Integer version;

    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}