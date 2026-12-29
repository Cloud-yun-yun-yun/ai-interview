package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.yun.aiinterview.entity.UserModelConfig;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.UserModelConfigMapper;
import com.yun.aiinterview.pojo.dto.ModelConfigTestDTO;
import com.yun.aiinterview.pojo.dto.UserModelConfigSaveDTO;
import com.yun.aiinterview.pojo.vo.ModelConfigTestVO;
import com.yun.aiinterview.pojo.vo.UserModelConfigVO;
import com.yun.aiinterview.utils.CryptoUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 用户端模型配置服务：无登录体系，用 access_token 作为浏览器登录记忆。
 * 首次保存配置时生成随机 token；之后凭 token 拉取配置、保存修改、作为自助面试数据的归属身份。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class UserModelConfigService {

    /** 前端统一携带的客户端凭证请求头 */
    public static final String TOKEN_HEADER = "X-Client-Token";

    private static final Pattern WORKSPACE_PATTERN = Pattern.compile("^ws-[A-Za-z0-9]+$");
    private static final Set<String> CHAT_MODELS = Set.of("qwen3.7-flash", "qwen3.7-max");
    private static final Set<String> VOICES = Set.of("Tina", "Cici", "Ryan", "Katerina");
    private static final String DEFAULT_CHAT_MODEL = "qwen3.7-flash";
    private static final String DEFAULT_VOICE = "Tina";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserModelConfigMapper mapper;
    private final CryptoUtil cryptoUtil;
    private final ModelConfigService modelConfigService;

    /** 按 token 查配置；token 为空或不存在返回 null */
    public UserModelConfig findByToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return mapper.selectOne(new LambdaQueryWrapper<UserModelConfig>()
                .eq(UserModelConfig::getAccessToken, token.trim()));
    }

    /** 解析客户端身份：没有 token / token 无效直接拒绝 */
    public Long requireClientId(String token) {
        UserModelConfig config = findByToken(token);
        if (config == null) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "登录凭证已失效，请重新配置模型");
        }
        return config.getId();
    }

    /** 拉取当前 token 对应的模型配置；没有 token 或未配置返回 null */
    public UserModelConfigVO current(String token) {
        UserModelConfig config = findByToken(token);
        return config == null ? null : toVO(config);
    }

    /** 保存/更新模型配置：无有效 token 时新建并返回新 token，有有效 token 时更新原记录 */
    @Transactional
    public UserModelConfigVO save(String token, UserModelConfigSaveDTO dto) {
        if (dto == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "缺少模型配置参数");
        }
        String apiKey = dto.getApiKey() == null ? "" : dto.getApiKey().trim();
        String workspaceId = dto.getWorkspaceId() == null ? "" : dto.getWorkspaceId().trim();
        if (!WORKSPACE_PATTERN.matcher(workspaceId).matches()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "业务空间 ID 格式不正确，应形如 ws-xxxxxxxx");
        }
        if (!apiKey.isEmpty() && (apiKey.length() < 8 || apiKey.contains(" "))) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "API Key 格式不正确，请检查是否完整复制");
        }
        String chatModel = dto.getChatModel() != null && CHAT_MODELS.contains(dto.getChatModel().trim())
                ? dto.getChatModel().trim() : null;
        String voice = dto.getVoice() != null && VOICES.contains(dto.getVoice().trim())
                ? dto.getVoice().trim() : null;

        UserModelConfig existing = findByToken(token);
        if (existing == null && apiKey.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "首次配置请输入 API Key");
        }
        if (chatModel == null) {
            chatModel = existing != null && existing.getChatModel() != null ? existing.getChatModel() : DEFAULT_CHAT_MODEL;
        }
        if (voice == null) {
            voice = existing != null && existing.getVoice() != null ? existing.getVoice() : DEFAULT_VOICE;
        }

        LocalDateTime now = LocalDateTime.now();
        if (existing == null) {
            UserModelConfig created = UserModelConfig.builder()
                    .accessToken(generateToken())
                    .provider(UserModelConfig.PROVIDER_ALIYUN)
                    .apiKeyCipher(cryptoUtil.encrypt(apiKey))
                    .keyMask(maskOf(apiKey))
                    .workspaceId(workspaceId)
                    .chatModel(chatModel)
                    .voice(voice)
                    .createTime(now)
                    .updateTime(now)
                    .build();
            mapper.insert(created);
            log.info("用户端模型配置已创建：id={}, keyMask={}", created.getId(), created.getKeyMask());
            return toVO(created);
        }

        LambdaUpdateWrapper<UserModelConfig> update = new LambdaUpdateWrapper<UserModelConfig>()
                .eq(UserModelConfig::getId, existing.getId())
                .set(UserModelConfig::getWorkspaceId, workspaceId)
                .set(UserModelConfig::getChatModel, chatModel)
                .set(UserModelConfig::getVoice, voice)
                .set(UserModelConfig::getUpdateTime, now);
        if (!apiKey.isEmpty()) {
            update.set(UserModelConfig::getApiKeyCipher, cryptoUtil.encrypt(apiKey))
                    .set(UserModelConfig::getKeyMask, maskOf(apiKey));
        }
        mapper.update(null, update);
        return toVO(mapper.selectById(existing.getId()));
    }

    /**
     * 用户端测试连通性：优先用表单里的 Key / 业务空间，留空回退该 token 已保存配置；
     * 实际握手逻辑复用管理端 ModelConfigService。
     */
    public ModelConfigTestVO testConnection(String token, ModelConfigTestDTO dto) {
        String apiKey = dto == null || dto.getApiKey() == null ? "" : dto.getApiKey().trim();
        String workspaceId = dto == null || dto.getWorkspaceId() == null ? "" : dto.getWorkspaceId().trim();
        UserModelConfig existing = findByToken(token);
        if (existing != null) {
            if (apiKey.isEmpty()) {
                try {
                    apiKey = cryptoUtil.decrypt(existing.getApiKeyCipher());
                } catch (RuntimeException e) {
                    return new ModelConfigTestVO(false, "已保存的 API Key 解密失败，请重新填写", null);
                }
            }
            if (workspaceId.isEmpty() && existing.getWorkspaceId() != null) {
                workspaceId = existing.getWorkspaceId().trim();
            }
        }
        return modelConfigService.testConnection(apiKey, workspaceId);
    }

    private UserModelConfigVO toVO(UserModelConfig config) {
        String apiKey;
        try {
            apiKey = cryptoUtil.decrypt(config.getApiKeyCipher());
        } catch (RuntimeException e) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "模型配置解密失败，请重新配置 API Key");
        }
        return new UserModelConfigVO(
                config.getAccessToken(),
                apiKey,
                config.getKeyMask(),
                config.getWorkspaceId(),
                config.getChatModel() == null ? DEFAULT_CHAT_MODEL : config.getChatModel(),
                config.getVoice() == null ? DEFAULT_VOICE : config.getVoice());
    }

    private String generateToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private String maskOf(String apiKey) {
        if (apiKey.length() <= 8) {
            return "****" + apiKey;
        }
        return apiKey.substring(0, 4) + "****" + apiKey.substring(apiKey.length() - 4);
    }
}