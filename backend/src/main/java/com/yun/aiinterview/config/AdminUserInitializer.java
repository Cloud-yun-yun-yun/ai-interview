package com.yun.aiinterview.config;

import com.yun.aiinterview.entity.AdminUser;
import com.yun.aiinterview.service.AdminUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 首次启动时写入默认管理端账号：admin / 123456。
 * 只在 admin_user 表为空时插入，后续改密码/加账号直接在表里操作即可，不会被覆盖。
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdminUserInitializer implements ApplicationRunner {

    private static final String DEFAULT_USERNAME = "admin";
    private static final String DEFAULT_PASSWORD = "123456";

    private final AdminUserService adminUserService;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) {
        long count = adminUserService.count();
        if (count > 0) {
            return;
        }
        adminUserService.save(AdminUser.builder()
                .username(DEFAULT_USERNAME)
                .password(passwordEncoder.encode(DEFAULT_PASSWORD))
                .nickname("超级管理员")
                .status(AdminUser.STATUS_ACTIVE)
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .build());
        log.info("已初始化默认管理端账号：{} / {}（请尽快修改密码）", DEFAULT_USERNAME, DEFAULT_PASSWORD);
    }
}