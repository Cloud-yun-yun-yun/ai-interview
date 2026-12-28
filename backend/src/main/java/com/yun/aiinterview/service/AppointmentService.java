package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.yun.aiinterview.entity.Appointment;
import com.yun.aiinterview.entity.CandidateResume;
import com.yun.aiinterview.entity.InviteCode;
import com.yun.aiinterview.entity.ModelConfig;
import com.yun.aiinterview.entity.VoiceInterviewConfig;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.AppointmentMapper;
import com.yun.aiinterview.mapper.CandidateResumeMapper;
import com.yun.aiinterview.mapper.InviteCodeMapper;
import com.yun.aiinterview.mapper.ModelConfigMapper;
import com.yun.aiinterview.mapper.VoiceInterviewConfigMapper;
import com.yun.aiinterview.pojo.dto.AppointmentCreateDTO;
import com.yun.aiinterview.pojo.dto.AppointmentSendInviteDTO;
import com.yun.aiinterview.pojo.dto.AppointmentUpdateDTO;
import com.yun.aiinterview.pojo.vo.AppointmentVO;
import com.yun.aiinterview.utils.InviteCodeGenerator;
import com.yun.aiinterview.utils.SecurityUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 约面：一次面试的计划单 = 一个人 + 一套配置 + 可选简历 + 一个专属邀请码。
 * 配置挂在这里（一次面试一套参数，天然唯一），码只是这单的凭证，一码一人。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AppointmentService {

    private final AppointmentMapper appointmentMapper;
    private final VoiceInterviewConfigMapper configMapper;
    private final CandidateResumeMapper resumeMapper;
    private final InviteCodeMapper inviteCodeMapper;
    private final InviteCodeService inviteCodeService;
    private final ModelConfigMapper modelConfigMapper;

    public List<AppointmentVO> list() {
        List<Appointment> rows = appointmentMapper.selectList(
                new LambdaQueryWrapper<Appointment>().orderByDesc(Appointment::getId));
        if (rows.isEmpty()) {
            return List.of();
        }

        Set<Long> configIds = rows.stream().map(Appointment::getVoiceConfigId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> configNames = configIds.isEmpty() ? Map.of()
                : configMapper.selectBatchIds(configIds).stream()
                        .collect(Collectors.toMap(VoiceInterviewConfig::getId,
                                VoiceInterviewConfig::getConfigName, (a, b) -> a));

        Set<Long> resumeIds = rows.stream().map(Appointment::getResumeId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> resumeNames = resumeIds.isEmpty() ? Map.of()
                : resumeMapper.selectBatchIds(resumeIds).stream()
                        .collect(Collectors.toMap(CandidateResume::getId,
                                CandidateResume::getName, (a, b) -> a));

        // 码从自己这边指向约面（invite_code.appointment_id），一码一人，所以按约面 id 取回唯一一条
        Set<Long> appointmentIds = rows.stream().map(Appointment::getId).collect(Collectors.toSet());
        Map<Long, InviteCode> codeByAppointment = inviteCodeMapper.selectList(
                        new LambdaQueryWrapper<InviteCode>().in(InviteCode::getAppointmentId, appointmentIds))
                .stream()
                .collect(Collectors.toMap(InviteCode::getAppointmentId, c -> c, (a, b) -> a));

        return rows.stream()
                .map(a -> new AppointmentVO(
                        a.getId(),
                        a.getCandidateName(),
                        a.getCandidatePhone(),
                        a.getVoiceConfigId(),
                        configNames.getOrDefault(a.getVoiceConfigId(), "配置已删除"),
                        a.getResumeId(),
                        a.getResumeId() == null ? null : resumeNames.getOrDefault(a.getResumeId(), "简历已删除"),
                        codeByAppointment.containsKey(a.getId()) ? codeByAppointment.get(a.getId()).getId() : null,
                        codeByAppointment.containsKey(a.getId())
                                ? InviteCodeGenerator.format(codeByAppointment.get(a.getId()).getCode()) : null,
                        a.getInterviewTime(),
                        a.getStatus(),
                        a.getRemark(),
                        a.getCreateTime()))
                .toList();
    }

    public Long create(AppointmentCreateDTO dto) {
        VoiceInterviewConfig config = configMapper.selectById(dto.getVoiceConfigId());
        if (config == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "面试配置不存在：" + dto.getVoiceConfigId());
        }
        if (dto.getResumeId() != null && resumeMapper.selectById(dto.getResumeId()) == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "简历不存在：" + dto.getResumeId());
        }
        requireModelReady(config);
        requireNotPast(dto.getInterviewTime());

        Appointment appointment = Appointment.builder()
                .candidateName(dto.getCandidateName().trim())
                .candidatePhone(dto.getCandidatePhone().trim())
                .voiceConfigId(config.getId())
                .resumeId(dto.getResumeId())
                .interviewTime(dto.getInterviewTime())
                .status(Appointment.STATUS_PENDING)
                .remark(dto.getRemark())
                .createBy(SecurityUtil.getCurrentUserId())
                .build();
        appointmentMapper.insert(appointment);
        log.info("新建约面：id={}, 候选人={}, 配置={}",
                appointment.getId(), appointment.getCandidateName(), config.getConfigName());
        return appointment.getId();
    }

    /**
     * 发送邀请码：一码一人，把码占用给这条约面（写 invite_code.appointment_id + used_at）。
     * 配置不用动 —— 它在约面上已经定了，码不再携带考试参数。
     */
    public void sendInvite(Long id, AppointmentSendInviteDTO dto) {
        Appointment appointment = appointmentMapper.selectById(id);
        if (appointment == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "约面不存在：" + id);
        }
        if (Appointment.STATUS_CANCELLED.equals(appointment.getStatus())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "已取消的约面不能再发邀请码");
        }
        if (Appointment.STATUS_COMPLETED.equals(appointment.getStatus())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "已完成的约面不能再发邀请码");
        }

        InviteCode code = inviteCodeService.requireUsable(dto.getInviteCodeId());
        inviteCodeService.occupy(code.getId(), id);

        Appointment update = new Appointment();
        update.setId(id);
        update.setStatus(Appointment.STATUS_CONFIRMED);
        appointmentMapper.updateById(update);
        log.info("约面 {} 发送邀请码 {}", id, InviteCodeGenerator.format(code.getCode()));
    }

    /**
     * 编辑约面：改人、改配置、改时间、换简历。
     * 带了 inviteCodeId 就同一次提交里发码/换码（先释放旧码，再占用新码），状态转「已约面」。
     */
    public void update(Long id, AppointmentUpdateDTO dto) {
        Appointment existing = appointmentMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "约面不存在：" + id);
        }
        VoiceInterviewConfig config = configMapper.selectById(dto.getVoiceConfigId());
        if (config == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "面试配置不存在：" + dto.getVoiceConfigId());
        }
        if (dto.getResumeId() != null && resumeMapper.selectById(dto.getResumeId()) == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "简历不存在：" + dto.getResumeId());
        }
        requireModelReady(config);
        requireNotPast(dto.getInterviewTime());

        // updateById 会忽略 null，清简历 / 清时间必须走 wrapper 显式 set
        LambdaUpdateWrapper<Appointment> update = new LambdaUpdateWrapper<Appointment>()
                .eq(Appointment::getId, id)
                .set(Appointment::getCandidateName, dto.getCandidateName().trim())
                .set(Appointment::getCandidatePhone, dto.getCandidatePhone().trim())
                .set(Appointment::getVoiceConfigId, config.getId())
                .set(Appointment::getResumeId, dto.getResumeId())
                .set(Appointment::getInterviewTime, dto.getInterviewTime())
                .set(Appointment::getRemark, dto.getRemark());

        if (dto.getInviteCodeId() != null) {
            InviteCode target = inviteCodeMapper.selectById(dto.getInviteCodeId());
            boolean sameCode = target != null && id.equals(target.getAppointmentId());
            if (!sameCode) {
                if (Appointment.STATUS_COMPLETED.equals(existing.getStatus())) {
                    throw new BusinessException(HttpStatus.BAD_REQUEST, "已完成的约面不能再发邀请码");
                }
                InviteCode code = inviteCodeService.requireUsable(dto.getInviteCodeId());
                inviteCodeService.releaseByAppointment(id);
                inviteCodeService.occupy(code.getId(), id);
                update.set(Appointment::getStatus, Appointment.STATUS_CONFIRMED);
                log.info("约面 {} 发送邀请码 {}", id, InviteCodeGenerator.format(code.getCode()));
            }
        }

        appointmentMapper.update(null, update);
        log.info("编辑约面：id={}, 候选人={}", id, dto.getCandidateName());
    }

    /** 删约面时把码释放回可用池，否则这个码就永远占着没人能用 */
    public void delete(Long id) {
        if (appointmentMapper.selectById(id) == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "约面不存在：" + id);
        }
        inviteCodeService.releaseByAppointment(id);
        appointmentMapper.deleteById(id);
        log.info("删除约面并释放邀请码：id={}", id);
    }

    /**
     * 约面前置校验：全局模型必须已经配置好，否则这场面试根本跑不起来，不允许约。
     * - 配置绑定了具体模型：该模型必须存在且启用；
     * - 配置用默认模型（modelConfigId 为空）：必须存在启用的默认全局模型。
     */
    private void requireModelReady(VoiceInterviewConfig config) {
        if (config.getModelConfigId() != null) {
            ModelConfig bound = modelConfigMapper.selectById(config.getModelConfigId());
            if (bound == null || !ModelConfig.STATUS_ACTIVE.equals(bound.getStatus())) {
                throw new BusinessException(HttpStatus.BAD_REQUEST,
                        "该面试配置绑定的全局模型未配置或已停用，请先前往「API Key 配置」完成模型配置后再约面");
            }
            return;
        }
        Long ready = modelConfigMapper.selectCount(new LambdaQueryWrapper<ModelConfig>()
                .eq(ModelConfig::getProvider, ModelConfig.PROVIDER_ALIYUN)
                .eq(ModelConfig::getStatus, ModelConfig.STATUS_ACTIVE)
                .eq(ModelConfig::getIsDefault, true));
        if (ready == null || ready == 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "全局模型尚未配置，请先前往「API Key 配置」完成阿里云百炼模型配置后再约面");
        }
    }

    /** 约面时间只到小时粒度，比较基准也取「当前整点」，不允许约在过去 */
    private void requireNotPast(LocalDateTime interviewTime) {
        if (interviewTime == null) {
            return;
        }
        LocalDateTime currentHour = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS);
        if (interviewTime.isBefore(currentHour)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "预约时间不能早于当前时间");
        }
    }
}