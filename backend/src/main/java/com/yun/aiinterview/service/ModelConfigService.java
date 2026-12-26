package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yun.aiinterview.entity.ModelConfig;
import com.yun.aiinterview.mapper.ModelConfigMapper;
import com.yun.aiinterview.pojo.vo.ModelConfigOptionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 模型配置只读服务：给考试配置的下拉框取选项。
 * 新增/修改 Key 的写入逻辑等 CryptoUtil 就绪后再补。
 */
@Service
@RequiredArgsConstructor
public class ModelConfigService {

    private final ModelConfigMapper modelConfigMapper;

    public List<ModelConfigOptionVO> listOptions() {
        return modelConfigMapper.selectList(
                        new LambdaQueryWrapper<ModelConfig>()
                                .eq(ModelConfig::getStatus, ModelConfig.STATUS_ACTIVE)
                                .orderByDesc(ModelConfig::getIsDefault)
                                .orderByDesc(ModelConfig::getId))
                .stream()
                .map(c -> new ModelConfigOptionVO(c.getId(), labelOf(c), c.getIsDefault()))
                .collect(Collectors.toList());
    }

    private String labelOf(ModelConfig config) {
        String mask = config.getKeyMask() == null ? "未命名" : config.getKeyMask();
        return Boolean.TRUE.equals(config.getIsDefault()) ? mask + "（默认）" : mask;
    }
}