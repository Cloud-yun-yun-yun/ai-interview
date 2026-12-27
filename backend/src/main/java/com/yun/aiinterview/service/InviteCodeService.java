package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.yun.aiinterview.entity.Appointment;
import com.yun.aiinterview.entity.InviteCode;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.AppointmentMapper;
import com.yun.aiinterview.mapper.InviteCodeMapper;
import com.yun.aiinterview.pojo.dto.InviteCodeCreateDTO;
import com.yun.aiinterview.pojo.vo.InviteCodeVO;
import com.yun.aiinterview.utils.InviteCodeGenerator;
import com.yun.aiinterview.utils.SecurityUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 邀请码业务：一码一人。
 * 生成时只定有效期；发给某条约面时占用（appointment_id + used_at），
 * 可用 = 已启用 且 未过期 且 未被占用。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class InviteCodeService {

    /** 撞码重试次数：10 位 Base32 碰撞概率极低，3 次足够 */
    private static final int MAX_RETRY = 3;

    private final InviteCodeMapper inviteCodeMapper;
    private final AppointmentMapper appointmentMapper;

    /**
     * 生成一个库中不存在的邀请码（入库格式，大写、无分隔符）。
     * 唯一索引是最后一道保险，这里先查一次减少异常。
     */
    public String nextCode() {
        for (int i = 1; i <= MAX_RETRY; i++) {
            String code = InviteCodeGenerator.generate();
            Long exists = inviteCodeMapper.selectCount(
                    new LambdaQueryWrapper<InviteCode>().eq(InviteCode::getCode, code));
            if (exists == null || exists == 0) {
                return code;
            }
            log.warn("邀请码碰撞，第 {} 次重试：{}", i, code);
        }
        throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "邀请码生成失败，请重试");
    }

    public List<InviteCodeVO> list() {
        List<InviteCode> codes = inviteCodeMapper.selectList(
                new LambdaQueryWrapper<InviteCode>().orderByDesc(InviteCode::getId));
        if (codes.isEmpty()) {
            return List.of();
        }

        // 已被占用的码，带上占用人的姓名，列表上直接能看出“这个码给谁了”
        Set<Long> appointmentIds = codes.stream()
                .map(InviteCode::getAppointmentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> names = appointmentIds.isEmpty() ? Map.of()
                : appointmentMapper.selectBatchIds(appointmentIds).stream()
                        .collect(Collectors.toMap(Appointment::getId,
                                Appointment::getCandidateName, (a, b) -> a));

        return codes.stream()
                .map(c -> new InviteCodeVO(
                        c.getId(),
                        InviteCodeGenerator.format(c.getCode()),
                        c.getCode(),
                        c.getExpireAt(),
                        Boolean.TRUE.equals(c.getEnabled()),
                        c.getAppointmentId(),
                        c.getAppointmentId() == null ? null : names.getOrDefault(c.getAppointmentId(), "约面已删除"),
                        c.getUsedAt(),
                        c.getCreateTime()))
                .toList();
    }

    public InviteCodeVO create(InviteCodeCreateDTO dto) {
        if (dto.getExpireAt() != null && dto.getExpireAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "有效期必须晚于当前时间");
        }

        String code = nextCode();
        InviteCode entity = InviteCode.builder()
                .code(code)
                .expireAt(dto.getExpireAt())
                .enabled(true)
                .remark(dto.getRemark())
                .createBy(SecurityUtil.getCurrentUserId())
                .build();
        inviteCodeMapper.insert(entity);
        log.info("生成邀请码：code={}", code);

        InviteCode saved = inviteCodeMapper.selectById(entity.getId());
        return new InviteCodeVO(
                saved.getId(),
                InviteCodeGenerator.format(saved.getCode()),
                saved.getCode(),
                saved.getExpireAt(),
                Boolean.TRUE.equals(saved.getEnabled()),
                null,
                null,
                null,
                saved.getCreateTime());
    }

    /** 启用/禁用：禁用后任何入口都发不出这个码，有效期与占用记录保留 */
    public void setEnabled(Long id, boolean enabled) {
        InviteCode code = inviteCodeMapper.selectById(id);
        if (code == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "邀请码不存在：" + id);
        }
        InviteCode update = new InviteCode();
        update.setId(id);
        update.setEnabled(enabled);
        inviteCodeMapper.updateById(update);
        log.info("邀请码 {} 已{}", InviteCodeGenerator.format(code.getCode()), enabled ? "启用" : "禁用");
    }

    /**
     * 取一个「现在就能用」的邀请码：禁用 / 过期 / 已被占用 都直接报错。
     * 一码一人：占用判断就是 appointment_id 是否为空，唯一索引兜底。
     */
    public InviteCode requireUsable(Long id) {
        InviteCode code = inviteCodeMapper.selectById(id);
        if (code == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "邀请码不存在：" + id);
        }
        if (!Boolean.TRUE.equals(code.getEnabled())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "该邀请码已被禁用");
        }
        if (code.getExpireAt() != null && code.getExpireAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "该邀请码已过期");
        }
        if (code.getAppointmentId() != null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "该邀请码已被分配给其他候选人");
        }
        return code;
    }

    /** 发码：把码占给某条约面，写入 used_at */
    public void occupy(Long codeId, Long appointmentId) {
        InviteCode update = new InviteCode();
        update.setId(codeId);
        update.setAppointmentId(appointmentId);
        update.setUsedAt(LocalDateTime.now());
        inviteCodeMapper.updateById(update);
        log.info("邀请码 {} 已占用给约面 {}", codeId, appointmentId);
    }

    /** 约面被删时释放它的码，让码回到可用池里 */
    public void releaseByAppointment(Long appointmentId) {
        inviteCodeMapper.update(null, new LambdaUpdateWrapper<InviteCode>()
                .eq(InviteCode::getAppointmentId, appointmentId)
                .set(InviteCode::getAppointmentId, null)
                .set(InviteCode::getUsedAt, null));
    }
}