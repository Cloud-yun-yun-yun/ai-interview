package com.yun.aiinterview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yun.aiinterview.entity.InterviewRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 企业端面试记录：条件查询用 LambdaQueryWrapper，不写手写 SQL。
 */
@Mapper
public interface InterviewRecordMapper extends BaseMapper<InterviewRecord> {
}