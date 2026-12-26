package com.yun.aiinterview.controller.admin;

import com.yun.aiinterview.entity.AdminUser;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.pojo.dto.AdminLoginDTO;
import com.yun.aiinterview.pojo.vo.AdminLoginVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.AdminUserService;
import com.yun.aiinterview.utils.JwtUtil;
import com.yun.aiinterview.utils.SecurityUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/**
 * 管理端登录：账号来自 admin_user，密码 BCrypt 校验，签发 role=ADMIN 的 JWT。
 */
@RestController
@RequestMapping("/api/admin/auth")
@RequiredArgsConstructor
public class AdminAuthController {

    private final AdminUserService adminUserService;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @PostMapping("/login")
    public Result<AdminLoginVO> login(@Valid @RequestBody AdminLoginDTO dto) {
        AdminUser admin = adminUserService.lambdaQuery()
                .eq(AdminUser::getUsername, dto.username().trim())
                .one();
        // 账号不存在与密码错误返回同一提示，避免探测账号
        if (admin == null || !passwordEncoder.matches(dto.password(), admin.getPassword())) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "账号或密码错误");
        }
        if (AdminUser.STATUS_DISABLED.equals(admin.getStatus())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "该账号已停用，请联系管理员");
        }

        adminUserService.lambdaUpdate()
                .eq(AdminUser::getId, admin.getId())
                .set(AdminUser::getLastLoginTime, LocalDateTime.now())
                .update();

        String token = jwtUtil.generateToken(admin.getId(), JwtUtil.ROLE_ADMIN);
        String nickname = admin.getNickname() == null || admin.getNickname().isBlank()
                ? admin.getUsername() : admin.getNickname();
        return Result.success(new AdminLoginVO(token, admin.getId(), admin.getUsername(), nickname));
    }

    /** 前端刷新页面时用 token 换回当前登录人，token 失效会走 401 */
    @GetMapping("/me")
    public Result<AdminLoginVO> me() {
        Long adminId = SecurityUtil.getCurrentUserId();
        AdminUser admin = adminId == null ? null : adminUserService.getById(adminId);
        if (admin == null) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "登录已过期，请重新登录");
        }
        return Result.success(new AdminLoginVO(null, admin.getId(), admin.getUsername(),
                admin.getNickname() == null ? admin.getUsername() : admin.getNickname()));
    }

    /** 无状态 JWT，退出只需前端丢弃 token；保留接口便于以后做黑名单 */
    @PostMapping("/logout")
    public Result<Void> logout() {
        return Result.success(null);
    }
}