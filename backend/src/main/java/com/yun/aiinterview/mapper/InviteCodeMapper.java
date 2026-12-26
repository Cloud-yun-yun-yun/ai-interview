package com.yun.aiinterview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yun.aiinterview.entity.InviteCode;
import org.apache.ibatis.annotations.Mapper;

/**
 * 邀请码 Mapper。
 * 查询、计数一律用 MyBatis-Plus 的 Wrapper，不写自定义 SQL。
 */
@Mapper
public interface InviteCodeMapper extends BaseMapper<InviteCode> {
}