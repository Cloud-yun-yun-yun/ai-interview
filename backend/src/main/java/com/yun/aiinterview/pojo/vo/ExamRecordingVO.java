package com.yun.aiinterview.pojo.vo;

import java.time.LocalDateTime;

/**
 * 管理端获取单场面试录像：返回 MinIO 预签名访问地址（默认 1 小时有效），前端直接用于播放 / 下载。
 */
public record ExamRecordingVO(
        String url,
        String objectKey,
        Long size,
        LocalDateTime uploadTime,
        Integer expiresInSeconds
) {
}