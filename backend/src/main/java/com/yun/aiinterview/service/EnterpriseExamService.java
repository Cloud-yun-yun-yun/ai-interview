package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yun.aiinterview.entity.Appointment;
import com.yun.aiinterview.entity.CandidateResume;
import com.yun.aiinterview.entity.InterviewDialogue;
import com.yun.aiinterview.entity.InterviewRecord;
import com.yun.aiinterview.entity.VoiceInterviewConfig;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.AppointmentMapper;
import com.yun.aiinterview.mapper.CandidateResumeMapper;
import com.yun.aiinterview.mapper.InterviewDialogueMapper;
import com.yun.aiinterview.mapper.InterviewRecordMapper;
import com.yun.aiinterview.mapper.VoiceInterviewConfigMapper;
import com.yun.aiinterview.pojo.dto.ExamCodeDTO;
import com.yun.aiinterview.pojo.dto.ExamDialogueDTO;
import com.yun.aiinterview.pojo.dto.ExamIdentityDTO;
import com.yun.aiinterview.pojo.vo.ExamInfoVO;
import com.yun.aiinterview.pojo.vo.ExamInviteCheckVO;
import com.yun.aiinterview.pojo.vo.ExamSessionVO;
import com.yun.aiinterview.pojo.vo.ExamVoiceVO;
import com.yun.aiinterview.pojo.vo.InterviewPromptVO;
import com.yun.aiinterview.utils.InviteCodeGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 企业邀约面试（候选人入口）：
 * 邀请码校验 -> 姓名/手机号核验 -> 查看约面信息 -> 登记正式考试（interview_record）-> 开始/结束。
 * <p>
 * 邀请码是 appointment 上的字段，直接按码查约面；考试记录与个人自助会话（voice_interview_session）分表。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class EnterpriseExamService {

    private final AppointmentMapper appointmentMapper;
    private final VoiceInterviewConfigMapper voiceConfigMapper;
    private final CandidateResumeMapper candidateResumeMapper;
    private final InterviewRecordMapper interviewRecordMapper;
    private final InterviewDialogueMapper interviewDialogueMapper;
    private final InterviewPromptService interviewPromptService;
    private final MinioStorageService minioStorageService;
    private final ModelConfigService modelConfigService;

    /** 一次校验取齐的两张表：约面、面试配置 */
    private record Resolved(Appointment appointment, VoiceInterviewConfig config) {
    }

    // ==================== 第一步：校验邀请码 ====================

    public ExamInviteCheckVO checkInvite(ExamCodeDTO dto) {
        Resolved r = resolve(dto == null ? null : dto.getCode());
        String code = r.appointment().getInviteCode();
        return new ExamInviteCheckVO(
                InviteCodeGenerator.normalize(code),
                InviteCodeGenerator.format(code));
    }

    // ==================== 第二步：补全个人信息并展示约面信息 ====================

    public ExamInfoVO verifyIdentity(ExamIdentityDTO dto) {
        Resolved r = resolve(dto == null ? null : dto.getCode());
        verifyIdentity(r.appointment(), dto == null ? null : dto.getName(), dto == null ? null : dto.getPhone());

        Appointment a = r.appointment();
        VoiceInterviewConfig c = r.config();
        String resumeName = null;
        if (a.getResumeId() != null) {
            CandidateResume resume = candidateResumeMapper.selectById(a.getResumeId());
            resumeName = resume == null ? "简历已删除" : resume.getName();
        }
        return new ExamInfoVO(
                a.getCandidateName(),
                a.getCandidatePhone(),
                c.getDirectionName(),
                c.getConfigName(),
                c.getDurationMinutes(),
                a.getInterviewTime(),
                resumeName,
                a.getRemark());
    }

    // ==================== 第三步：登记考试会话（点击「进入面试」） ====================

    public ExamSessionVO startSession(ExamIdentityDTO dto) {
        Resolved r = resolve(dto == null ? null : dto.getCode());
        verifyIdentity(r.appointment(), dto == null ? null : dto.getName(), dto == null ? null : dto.getPhone());

        Appointment a = r.appointment();
        VoiceInterviewConfig c = r.config();

        // 同一约面已有未结束的正式考试：直接复用，刷新 / 重复点击不产生多条记录
        InterviewRecord existing = latestRecord(a.getId());
        if (existing != null) {
            if (InterviewRecord.STATUS_FINISHED.equals(existing.getSessionStatus())) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "该约面已完成，无法再次进入");
            }
            if (InterviewRecord.STATUS_CREATED.equals(existing.getSessionStatus())
                    || InterviewRecord.STATUS_IN_PROGRESS.equals(existing.getSessionStatus())) {
                return toSessionVO(existing, c);
            }
        }

        String resumeName = null;
        if (a.getResumeId() != null) {
            CandidateResume resume = candidateResumeMapper.selectById(a.getResumeId());
            resumeName = resume == null ? null : resume.getName();
        }

        LocalDateTime now = LocalDateTime.now();
        String sessionId = UUID.randomUUID().toString().replace("-", "");
        InterviewRecord record = InterviewRecord.builder()
                .sessionId(sessionId)
                .appointmentId(a.getId())
                .candidateName(a.getCandidateName())
                .candidatePhone(a.getCandidatePhone())
                .directionId(c.getDirectionId())
                .directionName(c.getDirectionName())
                .resumeId(a.getResumeId())
                .resumeName(resumeName)
                .durationMinutes(c.getDurationMinutes())
                .sessionStatus(InterviewRecord.STATUS_CREATED)
                .videoStatus(InterviewRecord.VIDEO_NONE)
                .createTime(now)
                .updateTime(now)
                .build();
        interviewRecordMapper.insert(record);

        log.info("企业面试登记：sessionId={}, appointmentId={}, candidate={}",
                sessionId, a.getId(), a.getCandidateName());
        return toSessionVO(record, c);
    }

    /** 考试页加载 / 刷新：按 sessionId 取会话详情与提示词（已超时的进行中记录顺手结算为已完成） */
    public ExamSessionVO getSession(String sessionId) {
        InterviewRecord record = requireRecord(sessionId);
        finalizeIfExpired(record);
        return toSessionVO(record, configOf(record));
    }

    /** 点击开始面试：CREATED -> IN_PROGRESS，写入开始时间（已开始则幂等返回） */
    public ExamSessionVO beginSession(String sessionId) {
        InterviewRecord record = requireRecord(sessionId);
        finalizeIfExpired(record);
        if (InterviewRecord.STATUS_FINISHED.equals(record.getSessionStatus())
                || InterviewRecord.STATUS_ABORTED.equals(record.getSessionStatus())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "本场面试已结束，无法再次开始");
        }
        // 约面时间是完成截止时间：超过截止时间不能再开考
        LocalDateTime deadline = deadlineOf(record);
        if (deadline != null && !deadline.isAfter(LocalDateTime.now())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "已超过本次约面的截止时间，无法开始面试");
        }
        if (InterviewRecord.STATUS_CREATED.equals(record.getSessionStatus())) {
            LocalDateTime now = LocalDateTime.now();
            record.setSessionStatus(InterviewRecord.STATUS_IN_PROGRESS);
            record.setStartTime(now);
            record.setUpdateTime(now);
            interviewRecordMapper.updateById(record);
            log.info("企业面试开始计时：sessionId={}", sessionId);
        }
        return toSessionVO(record, configOf(record));
    }

    /**
     * 用户确认结束面试 / 倒计时到点：
     * 已开始过 -> FINISHED，写实际用时，约面转 COMPLETED；
     * 从未开始（点了进入又直接结束）-> ABORTED，不占用这次约面，候选人可重新进入。
     * 注意：连接失败等非用户原因退出不会调用这里，记录保持原状态，可凭邀请码重新进入。
     */
    public void finishSession(String sessionId) {
        InterviewRecord record = requireRecord(sessionId);
        String status = record.getSessionStatus();
        if (InterviewRecord.STATUS_FINISHED.equals(status) || InterviewRecord.STATUS_ABORTED.equals(status)) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        if (record.getStartTime() == null) {
            record.setSessionStatus(InterviewRecord.STATUS_ABORTED);
            record.setEndTime(now);
            record.setUpdateTime(now);
            interviewRecordMapper.updateById(record);
            log.info("企业面试未开始即结束：sessionId={}", sessionId);
            return;
        }
        finalizeRecord(record, now);
    }

    /** 倒计时到点：进行中且已超过「预计时长」或「约面完成截止时间」的记录自动结算为已完成 */
    private void finalizeIfExpired(InterviewRecord record) {
        if (!InterviewRecord.STATUS_IN_PROGRESS.equals(record.getSessionStatus())) {
            return;
        }
        if (record.getStartTime() == null) {
            return;
        }
        LocalDateTime deadline = deadlineOf(record);
        if (deadline != null && !LocalDateTime.now().isBefore(deadline)) {
            finalizeRecord(record, deadline);
            log.info("企业面试超过约面截止时间自动结算：sessionId={}", record.getSessionId());
            return;
        }
        if (record.getDurationMinutes() == null) {
            return;
        }
        LocalDateTime durationEnd = record.getStartTime().plusMinutes(record.getDurationMinutes());
        if (LocalDateTime.now().isBefore(durationEnd)) {
            return;
        }
        finalizeRecord(record, durationEnd);
        log.info("企业面试超时自动结算：sessionId={}", record.getSessionId());
    }

    /** 终态结算：FINISHED + 实际用时 + 约面 COMPLETED（此后不可重新进入，不可补救） */
    private void finalizeRecord(InterviewRecord record, LocalDateTime endTime) {
        record.setSessionStatus(InterviewRecord.STATUS_FINISHED);
        record.setEndTime(endTime);
        if (record.getStartTime() != null) {
            long seconds = Math.max(0, Duration.between(record.getStartTime(), endTime).getSeconds());
            record.setDurationSeconds((int) Math.min(seconds, Integer.MAX_VALUE));
        }
        LocalDateTime now = LocalDateTime.now();
        record.setUpdateTime(now);
        interviewRecordMapper.updateById(record);

        Appointment update = new Appointment();
        update.setId(record.getAppointmentId());
        update.setStatus(Appointment.STATUS_COMPLETED);
        update.setUpdateTime(now);
        appointmentMapper.updateById(update);
        log.info("企业面试结束：sessionId={}, durationSeconds={}",
                record.getSessionId(), record.getDurationSeconds());
    }

    // ==================== 考试结束产物：录像 + 对话记忆 ====================

    /**
     * 上传本场面试录像（浏览器 MediaRecorder 录制的 webm）到 MinIO，
     * 成功后把对象键 / 大小 / 状态 / 上传时间写回 interview_record。
     */
    public void uploadRecording(String sessionId, MultipartFile file) {
        InterviewRecord record = requireRecord(sessionId);
        if (file == null || file.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "录像文件为空");
        }
        String objectKey = InterviewRecord.videoKeyOf(sessionId);
        try {
            minioStorageService.upload(objectKey, file);
        } catch (RuntimeException e) {
            markVideo(record.getId(), InterviewRecord.VIDEO_FAILED, objectKey, file.getSize(), null);
            throw e;
        }
        markVideo(record.getId(), InterviewRecord.VIDEO_READY, objectKey, file.getSize(), LocalDateTime.now());
        log.info("企业面试录像已归档：sessionId={}, objectKey={}, size={}", sessionId, objectKey, file.getSize());
    }

    private void markVideo(Long recordId, String status, String objectKey, Long size, LocalDateTime uploadTime) {
        InterviewRecord update = new InterviewRecord();
        update.setId(recordId);
        update.setVideoStatus(status);
        update.setVideoObjectKey(objectKey);
        update.setVideoSize(size);
        update.setVideoUploadTime(uploadTime);
        update.setUpdateTime(LocalDateTime.now());
        interviewRecordMapper.updateById(update);
    }

    /**
     * 保存本场对话记忆（文字版）：AI 提问 + 候选人回答（模型转写）。
     * 每条都带上约面 id、邀请码、考试会话 id、身份（AI / USER）与内容。
     */
    public int saveDialogues(String sessionId, ExamDialogueDTO dto) {
        InterviewRecord record = requireRecord(sessionId);
        if (dto == null || dto.getMessages() == null || dto.getMessages().isEmpty()) {
            return 0;
        }
        String inviteCode = findInviteCode(record.getAppointmentId());
        LocalDateTime now = LocalDateTime.now();
        int saved = 0;
        for (ExamDialogueDTO.Message msg : dto.getMessages()) {
            if (msg == null || msg.getContent() == null || msg.getContent().isBlank()) {
                continue;
            }
            String role = normalizeRole(msg.getRole());
            if (role == null) {
                continue;
            }
            InterviewDialogue row = InterviewDialogue.builder()
                    .appointmentId(record.getAppointmentId())
                    .inviteCode(inviteCode)
                    .sessionId(sessionId)
                    .role(role)
                    .content(msg.getContent().trim())
                    .createTime(now)
                    .build();
            interviewDialogueMapper.insert(row);
            saved++;
        }
        log.info("企业面试对话记忆落库：sessionId={}, count={}", sessionId, saved);
        return saved;
    }

    private String normalizeRole(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim().toUpperCase();
        if ("AI".equals(value) || "ASSISTANT".equals(value)) {
            return InterviewDialogue.ROLE_AI;
        }
        if ("USER".equals(value) || "CANDIDATE".equals(value)) {
            return InterviewDialogue.ROLE_USER;
        }
        return null;
    }

    private String findInviteCode(Long appointmentId) {
        if (appointmentId == null) {
            return null;
        }
        // 邀请码直接存在约面表上，完成面试也不清空，作为这单的历史快照
        Appointment appointment = appointmentMapper.selectById(appointmentId);
        return appointment == null ? null : appointment.getInviteCode();
    }

    // ==================== 内部方法 ====================

    /**
     * 校验一个邀请码现在能不能用：按 appointment.invite_code 查约面，
     * 约面存在、未取消/未完成、配置还在、未超过完成截止时间。
     * 任何一项不满足都给出明确原因，候选人能看懂该找面试官还是重新输入。
     */
    private Resolved resolve(String rawCode) {
        String normalized = InviteCodeGenerator.normalize(rawCode);
        if (normalized.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请输入邀请码");
        }
        if (!InviteCodeGenerator.isValid(rawCode)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "邀请码格式不正确，请检查后重新输入");
        }

        Appointment appointment = appointmentMapper.selectOne(
                new LambdaQueryWrapper<Appointment>().eq(Appointment::getInviteCode, normalized));
        if (appointment == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "邀请码不存在或已失效，请核对后重新输入");
        }
        if (Appointment.STATUS_CANCELLED.equals(appointment.getStatus())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "该约面已取消，无法参加面试");
        }
        if (Appointment.STATUS_COMPLETED.equals(appointment.getStatus())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "该约面已完成，无法再次进入");
        }
        // 约面时间是完成截止时间：超过后不能再进入面试
        if (appointment.getInterviewTime() != null && !appointment.getInterviewTime().isAfter(LocalDateTime.now())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "已超过本次约面的完成截止时间，无法参加面试，请联系面试官");
        }

        VoiceInterviewConfig config = voiceConfigMapper.selectById(appointment.getVoiceConfigId());
        if (config == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "面试配置不存在或已删除，请联系面试官");
        }
        return new Resolved(appointment, config);
    }

    /** 姓名 + 手机号必须与约面登记的一致，不一致统一提示，不区分是哪一项错 */
    private void verifyIdentity(Appointment appointment, String rawName, String rawPhone) {
        String name = rawName == null ? "" : rawName.trim();
        String phone = rawPhone == null ? "" : rawPhone.replaceAll("[\\s-]", "");
        if (name.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请填写您的姓名");
        }
        if (!phone.matches("^1[3-9]\\d{9}$")) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请填写正确的 11 位手机号");
        }
        String expectedName = appointment.getCandidateName() == null ? "" : appointment.getCandidateName().trim();
        String expectedPhone = appointment.getCandidatePhone() == null ? "" : appointment.getCandidatePhone().trim();
        if (!expectedName.equals(name) || !expectedPhone.equals(phone)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "姓名或手机号与约面信息不一致，请核对后重试");
        }
    }

    private InterviewRecord latestRecord(Long appointmentId) {
        return interviewRecordMapper.selectOne(
                new LambdaQueryWrapper<InterviewRecord>()
                        .eq(InterviewRecord::getAppointmentId, appointmentId)
                        .orderByDesc(InterviewRecord::getId)
                        .last("LIMIT 1"));
    }

    private InterviewRecord requireRecord(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "缺少面试会话标识");
        }
        InterviewRecord record = interviewRecordMapper.selectOne(
                new LambdaQueryWrapper<InterviewRecord>().eq(InterviewRecord::getSessionId, sessionId));
        if (record == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "面试会话不存在或已失效");
        }
        return record;
    }

    /**
     * 企业考试语音模型凭据：服务端按约面绑定的模型配置（未绑定用默认全局模型）解密下发，
     * 候选人浏览器不再保存管理端 API Key；已结束的考试不再下发。
     */
    public ExamVoiceVO voiceCredentials(String sessionId) {
        InterviewRecord record = requireRecord(sessionId);
        if (InterviewRecord.STATUS_FINISHED.equals(record.getSessionStatus())
                || InterviewRecord.STATUS_ABORTED.equals(record.getSessionStatus())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "本场面试已结束，无法获取语音模型配置");
        }
        VoiceInterviewConfig config = configOf(record);
        ModelConfigService.ResolvedModel model = modelConfigService.resolveForConfig(config);
        String voice = config == null || config.getVoice() == null || config.getVoice().isBlank()
                ? VoiceInterviewConfig.DEFAULT_VOICE : config.getVoice();
        return new ExamVoiceVO(model.apiKey(), model.workspaceId(), voice);
    }

    /** 约面的完成截止时间（无约面或无排期返回 null） */
    private LocalDateTime deadlineOf(InterviewRecord record) {
        if (record.getAppointmentId() == null) {
            return null;
        }
        Appointment appointment = appointmentMapper.selectById(record.getAppointmentId());
        return appointment == null ? null : appointment.getInterviewTime();
    }

    /** 从记录反查面试配置（约面或配置被删时返回 null，走快照兜底） */
    private VoiceInterviewConfig configOf(InterviewRecord record) {
        if (record.getAppointmentId() == null) {
            return null;
        }
        Appointment appointment = appointmentMapper.selectById(record.getAppointmentId());
        if (appointment == null || appointment.getVoiceConfigId() == null) {
            return null;
        }
        return voiceConfigMapper.selectById(appointment.getVoiceConfigId());
    }

    private ExamSessionVO toSessionVO(InterviewRecord record, VoiceInterviewConfig config) {
        String instructions = "";
        try {
            String jdText = config == null ? null : config.getJdText();
            InterviewPromptVO prompt = interviewPromptService.buildEnterpriseInstructions(
                    record.getDirectionId(), jdText, record.getResumeId());
            instructions = prompt.instructions();
        } catch (Exception e) {
            log.warn("企业面试提示词编排失败，sessionId={}: {}", record.getSessionId(), e.getMessage());
        }

        Long remainingSeconds = null;
        if (record.getStartTime() != null) {
            LocalDateTime now = LocalDateTime.now();
            // 已开始：剩余时间取「预计时长剩余」与「距约面完成截止时间」两者较小值
            Long remaining = null;
            if (record.getDurationMinutes() != null) {
                long total = record.getDurationMinutes() * 60L;
                long elapsed = Math.max(0, Duration.between(record.getStartTime(), now).getSeconds());
                remaining = Math.max(0, total - elapsed);
            }
            LocalDateTime deadline = deadlineOf(record);
            if (deadline != null) {
                long untilDeadline = Math.max(0, Duration.between(now, deadline).getSeconds());
                remaining = remaining == null ? untilDeadline : Math.min(remaining, untilDeadline);
            }
            remainingSeconds = remaining;
        }
        String configName = config == null ? null : config.getConfigName();
        String voice = config == null || config.getVoice() == null || config.getVoice().isBlank()
                ? VoiceInterviewConfig.DEFAULT_VOICE : config.getVoice();

        return new ExamSessionVO(
                record.getSessionId(),
                record.getCandidateName(),
                record.getDirectionId(),
                record.getDirectionName(),
                configName,
                record.getResumeName(),
                record.getDurationMinutes(),
                voice,
                record.getSessionStatus(),
                record.getStartTime(),
                remainingSeconds,
                instructions);
    }
}