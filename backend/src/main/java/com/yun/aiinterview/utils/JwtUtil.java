package com.yun.aiinterview.utils;

import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTValidator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.TimeUnit;

/**
 * JWT 工具类：基于 Hutool 实现，无额外依赖。
 * 登录时签发 token（payload 放 userId + role），鉴权拦截器解析并校验签名/有效期。
 * role 用来区分用户端（USER）与管理端（ADMIN）令牌，两端共用同一密钥但权限互不越界。
 */
@Component
public class JwtUtil {

    private static final String CLAIM_USER_ID = "userId";
    /** 标准 sub 声明，便于与 TS 版（express）共用同一枚 token */
    private static final String CLAIM_SUB = "sub";
    /** 角色声明：USER / ADMIN */
    private static final String CLAIM_ROLE = "role";

    public static final String ROLE_USER = "USER";
    public static final String ROLE_ADMIN = "ADMIN";

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration-days:7}")
    private long expirationDays;

    private byte[] key() {
        return secret.getBytes(StandardCharsets.UTF_8);
    }

    /** 用户端 token */
    public String generateToken(Long userId) {
        return generateToken(userId, ROLE_USER);
    }

    /** 签发 token，有效期 expirationDays 天 */
    public String generateToken(Long userId, String role) {
        long now = System.currentTimeMillis();
        return JWT.create()
                .setPayload(CLAIM_USER_ID, userId)
                .setPayload(CLAIM_SUB, String.valueOf(userId))
                .setPayload(CLAIM_ROLE, role == null ? ROLE_USER : role)
                .setIssuedAt(new Date(now))
                .setExpiresAt(new Date(now + TimeUnit.DAYS.toMillis(expirationDays)))
                .setKey(key())
                .sign();
    }

    /** 解析并校验签名与有效期，返回 userId；无效或过期返回 null */
    public Long parseUserId(String token) {
        TokenPayload payload = parse(token);
        return payload == null ? null : payload.subjectId();
    }

    /** 解析 token（含角色）；无效或过期返回 null */
    public TokenPayload parse(String token) {
        try {
            JWT jwt = JWT.of(token).setKey(key());
            if (!jwt.verify()) {
                return null;
            }
            // verify() 只验签名，有效期需单独校验
            JWTValidator.of(jwt).validateDate();
            // Java 版签 userId，TS 版签 sub；两者都认，实现一次登录两边通用
            Object uid = jwt.getPayload(CLAIM_USER_ID);
            if (uid == null) {
                uid = jwt.getPayload(CLAIM_SUB);
            }
            if (uid == null) {
                return null;
            }
            Object role = jwt.getPayload(CLAIM_ROLE);
            return new TokenPayload(Long.valueOf(uid.toString()),
                    role == null ? ROLE_USER : role.toString());
        } catch (Exception e) {
            return null;
        }
    }

    /** token 载荷：主体 id + 角色 */
    public record TokenPayload(Long subjectId, String role) {
    }
}