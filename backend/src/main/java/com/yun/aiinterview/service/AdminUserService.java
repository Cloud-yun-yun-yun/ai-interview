package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yun.aiinterview.entity.AdminUser;
import com.yun.aiinterview.mapper.AdminUserMapper;
import org.springframework.stereotype.Service;

@Service
public class AdminUserService extends ServiceImpl<AdminUserMapper, AdminUser> {
}