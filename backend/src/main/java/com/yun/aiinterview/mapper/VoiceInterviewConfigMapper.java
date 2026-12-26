package com.yun.aiinterview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yun.aiinterview.entity.VoiceInterviewConfig;
import org.apache.ibatis.annotations.Mapper;

/**
 * 语音面试配置 Mapper。
 * 常规增删改查走 BaseMapper；按状态、方向筛选用 QueryWrapper 即可。
 */
@Mapper
public interface VoiceInterviewConfigMapper extends BaseMapper<VoiceInterviewConfig> {
}