package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yun.aiinterview.entity.Appointment;
import com.yun.aiinterview.entity.ModelConfig;
import com.yun.aiinterview.entity.VoiceInterviewConfig;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.AppointmentMapper;
import com.yun.aiinterview.mapper.ModelConfigMapper;
import com.yun.aiinterview.mapper.VoiceInterviewConfigMapper;
import com.yun.aiinterview.pojo.dto.ExamConfigCreateDTO;
import com.yun.aiinterview.pojo.enums.InterviewDirection;
import com.yun.aiinterview.pojo.vo.ExamConfigVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 语音面试配置：管理端列表与新增。
 * 配置名由方向 + 时长自动生成，新建后为 DRAFT，允许继续改。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ExamConfigService {

    /** 与前端音色卡片保持一致 */
    private static final Set<String> VOICES = Set.of("Tina", "Cici", "Ryan", "Katerina");

    /** 与数据库 CHECK 约束保持一致 */
    private static final Set<Integer> DURATIONS = Set.of(15, 20, 30, 45);

    private final VoiceInterviewConfigMapper configMapper;
    private final ModelConfigMapper modelConfigMapper;
    private final AppointmentMapper appointmentMapper;

    public List<ExamConfigVO> list() {
        List<VoiceInterviewConfig> configs = configMapper.selectList(
                new LambdaQueryWrapper<VoiceInterviewConfig>().orderByDesc(VoiceInterviewConfig::getId));
        if (configs.isEmpty()) {
            return List.of();
        }

        Set<Long> modelIds = configs.stream()
                .map(VoiceInterviewConfig::getModelConfigId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> maskById = modelIds.isEmpty() ? Map.of()
                : modelConfigMapper.selectBatchIds(modelIds).stream()
                        .collect(Collectors.toMap(ModelConfig::getId, ModelConfig::getKeyMask, (a, b) -> a));

        return configs.stream()
                .map(c -> new ExamConfigVO(
                        c.getId(),
                        c.getConfigName(),
                        c.getDirectionId(),
                        c.getDirectionName(),
                        c.getVoice(),
                        c.getDurationMinutes(),
                        c.getModelConfigId(),
                        c.getModelConfigId() == null ? "默认配置" : maskById.getOrDefault(c.getModelConfigId(), "已删除的配置"),
                        c.getRemark(),
                        c.getCreateTime()))
                .toList();
    }

    public Long create(ExamConfigCreateDTO dto) {
        InterviewDirection direction = InterviewDirection.fromId(dto.getDirectionId());
        if (direction == InterviewDirection.GENERAL) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "不支持的面试方向：" + dto.getDirectionId());
        }
        if (direction == InterviewDirection.CUSTOM) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "自定义方向需要填写 JD，请选择固定方向创建");
        }
        if (!VOICES.contains(dto.getVoice())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "不支持的音色：" + dto.getVoice());
        }
        if (dto.getDurationMinutes() == null || !DURATIONS.contains(dto.getDurationMinutes())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "时长只能是 15 / 20 / 30 / 45 分钟");
        }
        if (dto.getModelConfigId() != null) {
            ModelConfig modelConfig = modelConfigMapper.selectById(dto.getModelConfigId());
            if (modelConfig == null || !ModelConfig.STATUS_ACTIVE.equals(modelConfig.getStatus())) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "模型配置不存在或已停用");
            }
        }

        String configName = direction.getLabel() + " · " + dto.getDurationMinutes() + " 分钟";
        VoiceInterviewConfig config = VoiceInterviewConfig.builder()
                .configName(configName)
                .directionId(direction.getId())
                .directionName(direction.getLabel())
                .voice(dto.getVoice())
                .modelConfigId(dto.getModelConfigId())
                .durationMinutes(dto.getDurationMinutes())
                .version(1)
                .remark(dto.getRemark())
                .build();
        configMapper.insert(config);
        log.info("新增语音面试配置：id={}, name={}", config.getId(), configName);
        return config.getId();
    }

    public void delete(Long id) {
        VoiceInterviewConfig config = configMapper.selectById(id);
        if (config == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "配置不存在：" + id);
        }
        // 配置只被约面引用（邀请码不再带配置），有面试计划在用就不能删
        Long appointmentRefs = appointmentMapper.selectCount(
                new LambdaQueryWrapper<Appointment>().eq(Appointment::getVoiceConfigId, id));
        long appointmentCount = appointmentRefs == null ? 0 : appointmentRefs;
        if (appointmentCount > 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "该配置已被 " + appointmentCount + " 条约面使用，不能删除");
        }
        configMapper.deleteById(id);
        log.info("删除语音面试配置：id={}, name={}", id, config.getConfigName());
    }
}