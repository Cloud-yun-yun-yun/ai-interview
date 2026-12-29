package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yun.aiinterview.entity.InterviewRecord;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.InterviewRecordMapper;
import com.yun.aiinterview.pojo.vo.ExamRecordingVO;
import com.yun.aiinterview.pojo.vo.InterviewRecordVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 企业端面试记录：管理端只读列表 + 录像播放地址。
 * 创建与状态流转在候选人开考链路里做（凭码进入 → CREATED/IN_PROGRESS → FINISHED）。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class InterviewRecordService {

    /** 录像预签名地址有效期：1 小时（前端每次打开详情重新获取） */
    private static final int RECORDING_URL_EXPIRES_SECONDS = 3600;

    private final InterviewRecordMapper recordMapper;
    private final MinioStorageService minioStorageService;

    public List<InterviewRecordVO> list() {
        return recordMapper.selectList(
                        new LambdaQueryWrapper<InterviewRecord>()
                                .orderByDesc(InterviewRecord::getCreateTime)
                                .orderByDesc(InterviewRecord::getId))
                .stream()
                .map(r -> new InterviewRecordVO(
                        r.getSessionId(),
                        r.getAppointmentId(),
                        r.getCandidateName(),
                        r.getCandidatePhone(),
                        r.getDirectionId(),
                        r.getDirectionName(),
                        r.getResumeName(),
                        r.getDurationMinutes(),
                        r.getDurationSeconds(),
                        r.getStartTime(),
                        r.getEndTime(),
                        r.getSessionStatus(),
                        r.getVideoStatus(),
                        r.getCreateTime()))
                .toList();
    }

    /**
     * 获取某场面试的录像访问地址：仅 video_status = READY 且对象键存在时可取，
     * 返回 MinIO 预签名 GET 地址，前端直接播放 / 下载。
     */
    public ExamRecordingVO recording(String sessionId) {
        InterviewRecord record = recordMapper.selectOne(
                new LambdaQueryWrapper<InterviewRecord>().eq(InterviewRecord::getSessionId, sessionId));
        if (record == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "面试记录不存在：" + sessionId);
        }
        if (!InterviewRecord.VIDEO_READY.equals(record.getVideoStatus())
                || record.getVideoObjectKey() == null || record.getVideoObjectKey().isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "本场面试暂无可播放的录像（当前录像状态：" + videoStatusText(record.getVideoStatus()) + "）");
        }
        String url = minioStorageService.presignedGetUrl(record.getVideoObjectKey(), RECORDING_URL_EXPIRES_SECONDS);
        return new ExamRecordingVO(
                url,
                record.getVideoObjectKey(),
                record.getVideoSize(),
                record.getVideoUploadTime(),
                RECORDING_URL_EXPIRES_SECONDS);
    }

    private String videoStatusText(String status) {
        if (status == null || InterviewRecord.VIDEO_NONE.equals(status)) {
            return "未录制";
        }
        if (InterviewRecord.VIDEO_UPLOADING.equals(status)) {
            return "上传中";
        }
        if (InterviewRecord.VIDEO_READY.equals(status)) {
            return "可播放";
        }
        if (InterviewRecord.VIDEO_FAILED.equals(status)) {
            return "上传失败";
        }
        return status;
    }
}