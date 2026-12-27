package com.yun.aiinterview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yun.aiinterview.entity.Appointment;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AppointmentMapper extends BaseMapper<Appointment> {
}