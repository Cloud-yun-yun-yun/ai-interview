package com.yun.aiinterview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yun.aiinterview.entity.CandidateResume;
import org.apache.ibatis.annotations.Mapper;

/**
 * 候选人简历 Mapper（管理端上传）。
 */
@Mapper
public interface CandidateResumeMapper extends BaseMapper<CandidateResume> {
}