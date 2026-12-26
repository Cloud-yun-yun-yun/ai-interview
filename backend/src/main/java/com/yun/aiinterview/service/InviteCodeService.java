package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yun.aiinterview.entity.InviteCode;
import com.yun.aiinterview.entity.VoiceInterviewConfig;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.InviteCodeMapper;
import com.yun.aiinterview.mapper.VoiceInterviewConfigMapper;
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
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 邀请码业务：生成不重复的码、创建邀请码。
 * 绑定使用人、兑换校验等逻辑等约面与会话表就绪后再补。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class InviteCodeService {

    /** 撞码重试次数：10 位 Base32 碰撞概率极低，3 次足够 */
    private static final int MAX_RETRY = 3;

    private final InviteCodeMapper inviteCodeMapper;
    private final VoiceInterviewConfigMapper configMapper;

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

        Set<Long> configIds = codes.stream()
                .map(InviteCode::getVoiceConfigId)
                .collect(Collectors.toSet());
        Map<Long, String> configNames = configMapper.selectBatchIds(configIds).stream()
                .collect(Collectors.toMap(VoiceInterviewConfig::getId,
                        VoiceInterviewConfig::getConfigName, (a, b) -> a));

        return codes.stream()
                .map(c -> new InviteCodeVO(
                        c.getId(),
                        InviteCodeGenerator.format(c.getCode()),
                        c.getCode(),
                        c.getVoiceConfigId(),
                        configNames.getOrDefault(c.getVoiceConfigId(), "配置已删除"),
                        c.getMaxUses(),
                        c.getUsedCount(),
                        c.getExpireAt(),
                        c.getStatus(),
                        c.getCreateTime()))
                .toList();
    }

    public InviteCodeVO create(InviteCodeCreateDTO dto) {
        VoiceInterviewConfig config = configMapper.selectById(dto.getVoiceConfigId());
        if (config == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "面试配置不存在：" + dto.getVoiceConfigId());
        }
        if (dto.getExpireAt() != null && dto.getExpireAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "有效期必须晚于当前时间");
        }

        String code = nextCode();
        InviteCode entity = InviteCode.builder()
                .code(code)
                .voiceConfigId(config.getId())
                .status(InviteCode.STATUS_ACTIVE)
                .maxUses(dto.getMaxUses())
                .usedCount(0)
                .expireAt(dto.getExpireAt())
                .remark(dto.getRemark())
                .createBy(SecurityUtil.getCurrentUserId())
                .build();
        inviteCodeMapper.insert(entity);
        log.info("生成邀请码：code={}, voiceConfigId={}", code, config.getId());

        // 回查一次，拿到数据库生成的 create_time，避免返回 null
        InviteCode saved = inviteCodeMapper.selectById(entity.getId());
        return new InviteCodeVO(
                saved.getId(),
                InviteCodeGenerator.format(saved.getCode()),
                saved.getCode(),
                config.getId(),
                config.getConfigName(),
                saved.getMaxUses(),
                saved.getUsedCount(),
                saved.getExpireAt(),
                saved.getStatus(),
                saved.getCreateTime());
    }
}