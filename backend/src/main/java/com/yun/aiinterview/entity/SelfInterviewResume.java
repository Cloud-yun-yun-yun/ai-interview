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
 * 自助面试简历：上传时自动解析为文本入库，用户可在页面上查看并调整正文。
 */
@Data
@TableName("self_interview_resume")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SelfInterviewResume {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 归属用户端模型配置 id（user_model_config.id） */
    private Long clientId;

    /** 简历名称（默认取文件名） */
    private String name;

    /** 解析后的简历正文，可编辑 */
    private String content;

    /** 正文字符数 */
    private Integer textLength;

    /** 上传文件 SHA-256，可空 */
    private String fileHash;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}