package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yun.aiinterview.entity.InterviewRecord;
import com.yun.aiinterview.mapper.InterviewRecordMapper;
import com.yun.aiinterview.pojo.vo.InterviewRecordVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 企业端面试记录：管理端只读列表。
 * 创建与状态流转在候选人开考链路里做（凭码进入 → CREATED/IN_PROGRESS → FINISHED）。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class InterviewRecordService {

    private final InterviewRecordMapper recordMapper;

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
}