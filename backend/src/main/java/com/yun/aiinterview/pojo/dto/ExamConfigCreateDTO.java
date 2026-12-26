package com.yun.aiinterview.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理端新增语音面试配置的表单。
 * 配置名由后端按「方向 + 时长」生成，前端不用填。
 */
@Data
public class ExamConfigCreateDTO {

    /** 面试方向 id：frontend / backend / fullstack */
    @NotBlank(message = "请选择面试方向")
    private String directionId;

    /** 面试官音色：Tina / Cici / Ryan / Katerina */
    @NotBlank(message = "请选择音色")
    private String voice;

    /** 考试时长：15 / 20 / 30 / 45 */
    @NotNull(message = "请选择考试时长")
    private Integer durationMinutes;

    /** 模型配置 id，空表示使用默认配置 */
    private Long modelConfigId;

    @Size(max = 255, message = "备注最多 255 个字符")
    private String remark;
}