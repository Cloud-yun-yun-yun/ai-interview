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
 * 候选人简历：管理端上传，不绑定系统用户。
 * 与 user_resume（候选人自己上传）分开，后续约面/会话按需引用。
 */
@Data
@TableName("candidate_resume")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateResume {

    /** 管理端上传的简历文本上限，比用户端单页限制宽松一些 */
    public static final int MAX_TEXT_LENGTH = 20000;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 简历名称（文件名去扩展名） */
    private String name;

    /** 文件 SHA-256，用于去重 */
    private String fileHash;

    /** 解析后的纯文本 */
    private String content;

    /** 文本字符数 */
    private Integer textLength;

    private LocalDateTime createTime;
}