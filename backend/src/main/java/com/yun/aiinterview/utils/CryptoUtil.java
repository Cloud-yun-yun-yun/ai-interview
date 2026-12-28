package com.yun.aiinterview.utils;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * API Key 落库加密：AES-256-GCM，密文格式 v1:base64(iv):base64(cipher)。
 * 主密钥来自配置 model-config.secret（生产用环境变量 MODEL_CONFIG_SECRET 覆盖），
 * 经 SHA-256 派生 32 字节密钥；同一密钥才能解密，变更主密钥后旧密文需重新保存。
 */
@Component
@Slf4j
public class CryptoUtil {

    private static final String PREFIX = "v1";
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;

    @Value("${model-config.secret:ai-interview-local-model-config-secret-change-me}")
    private String secret;

    private SecretKeySpec keySpec;
    private final SecureRandom random = new SecureRandom();

    @PostConstruct
    void init() throws Exception {
        byte[] key = MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8));
        keySpec = new SecretKeySpec(key, "AES");
    }

    public String encrypt(String plain) {
        if (plain == null) {
            return null;
        }
        try {
            byte[] iv = new byte[IV_LENGTH];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            return PREFIX + ":" + Base64.getEncoder().encodeToString(iv) + ":"
                    + Base64.getEncoder().encodeToString(encrypted);
        } catch (Exception e) {
            log.error("API Key 加密失败", e);
            throw new IllegalStateException("API Key 加密失败：" + e.getMessage(), e);
        }
    }

    public String decrypt(String cipherText) {
        if (cipherText == null || cipherText.isBlank()) {
            return "";
        }
        String[] parts = cipherText.split(":");
        if (parts.length != 3 || !PREFIX.equals(parts[0])) {
            throw new IllegalStateException("API Key 密文格式不正确");
        }
        try {
            byte[] iv = Base64.getDecoder().decode(parts[1]);
            byte[] encrypted = Base64.getDecoder().decode(parts[2]);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("API Key 解密失败（加密密钥可能已变更）", e);
            throw new IllegalStateException("API Key 解密失败（加密密钥可能已变更，请重新保存配置）", e);
        }
    }
}