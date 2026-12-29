package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.yun.aiinterview.entity.ModelConfig;
import com.yun.aiinterview.entity.VoiceInterviewConfig;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.ModelConfigMapper;
import com.yun.aiinterview.pojo.dto.ModelConfigSaveDTO;
import com.yun.aiinterview.pojo.dto.ModelConfigTestDTO;
import com.yun.aiinterview.pojo.vo.ModelConfigOptionVO;
import com.yun.aiinterview.pojo.vo.ModelConfigTestVO;
import com.yun.aiinterview.pojo.vo.ModelConfigVO;
import com.yun.aiinterview.utils.CryptoUtil;
import com.yun.aiinterview.utils.SecurityUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 模型配置服务：管理端「API Key 配置」页的唯一数据源（model_config 表）。
 * 当前只接阿里云百炼：provider 固定 aliyun，模型固定 Qwen3.8-Omni-Flash-Realtime。
 * API Key AES-256-GCM 加密落库，管理端只回显尾号；候选人端企业考试凭据由服务端下发。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ModelConfigService {

    /** 实时语音全模态模型（与前端 DEFAULT_OMNI_MODEL 保持一致） */
    private static final String REALTIME_MODEL = "qwen3.8-omni-flash-realtime";
    private static final String BASE_HOST = "cn-beijing.maas.aliyuncs.com";
    private static final Pattern WORKSPACE_PATTERN = Pattern.compile("^ws-[A-Za-z0-9]+$");

    /** 连通性测试只用短超时，管理端点击后能尽快看到结果 */
    private static final HttpClient WS_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .build();

    private final ModelConfigMapper modelConfigMapper;
    private final CryptoUtil cryptoUtil;

    /** 考试配置下拉框选项（只返回脱敏标签） */
    public List<ModelConfigOptionVO> listOptions() {
        return modelConfigMapper.selectList(
                        new LambdaQueryWrapper<ModelConfig>()
                                .eq(ModelConfig::getStatus, ModelConfig.STATUS_ACTIVE)
                                .orderByDesc(ModelConfig::getIsDefault)
                                .orderByDesc(ModelConfig::getId))
                .stream()
                .map(c -> new ModelConfigOptionVO(c.getId(), labelOf(c), c.getIsDefault()))
                .collect(Collectors.toList());
    }

    /** 管理端页面拉取当前全局模型配置（只回显脱敏 Key），没有配置返回 null */
    public ModelConfigVO current() {
        ModelConfig config = currentEntity();
        return config == null ? null : toVO(config);
    }

    /**
     * 保存全局模型配置：
     * - 没有记录则新建（设为默认、启用）；
     * - 已有记录则更新（apiKey 留空 = 不修改已保存的 Key，只更新业务空间 ID）。
     */
    @Transactional
    public ModelConfigVO save(ModelConfigSaveDTO dto) {
        if (dto == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "缺少模型配置参数");
        }
        String apiKey = dto.getApiKey() == null ? "" : dto.getApiKey().trim();
        String workspaceId = dto.getWorkspaceId() == null ? "" : dto.getWorkspaceId().trim();
        if (!WORKSPACE_PATTERN.matcher(workspaceId).matches()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "业务空间 ID 格式不正确，应形如 ws-xxxxxxxx");
        }
        if (apiKey.isEmpty() && currentEntity() == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请输入 API Key");
        }
        if (!apiKey.isEmpty() && (apiKey.length() < 8 || apiKey.contains(" "))) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "API Key 格式不正确，请检查是否完整复制");
        }

        ModelConfig existing = currentEntity();
        LocalDateTime now = LocalDateTime.now();
        // 同一 provider 只允许一个默认配置：先把其它行的默认标记摘掉（部分唯一索引约束）
        modelConfigMapper.update(null, new LambdaUpdateWrapper<ModelConfig>()
                .eq(ModelConfig::getProvider, ModelConfig.PROVIDER_ALIYUN)
                .eq(ModelConfig::getIsDefault, true)
                .set(ModelConfig::getIsDefault, false)
                .set(ModelConfig::getUpdateTime, now));

        if (existing == null) {
            ModelConfig created = ModelConfig.builder()
                    .provider(ModelConfig.PROVIDER_ALIYUN)
                    .apiKeyCipher(cryptoUtil.encrypt(apiKey))
                    .keyMask(maskOf(apiKey))
                    .workspaceId(workspaceId)
                    .status(ModelConfig.STATUS_ACTIVE)
                    .isDefault(true)
                    .createBy(SecurityUtil.getCurrentUserId())
                    .createTime(now)
                    .updateTime(now)
                    .build();
            modelConfigMapper.insert(created);
            log.info("保存全局模型配置：新建 id={}, keyMask={}", created.getId(), created.getKeyMask());
        } else {
            LambdaUpdateWrapper<ModelConfig> update = new LambdaUpdateWrapper<ModelConfig>()
                    .eq(ModelConfig::getId, existing.getId())
                    .set(ModelConfig::getWorkspaceId, workspaceId)
                    .set(ModelConfig::getStatus, ModelConfig.STATUS_ACTIVE)
                    .set(ModelConfig::getIsDefault, true)
                    .set(ModelConfig::getUpdateTime, now);
            if (!apiKey.isEmpty()) {
                update.set(ModelConfig::getApiKeyCipher, cryptoUtil.encrypt(apiKey))
                        .set(ModelConfig::getKeyMask, maskOf(apiKey));
            }
            modelConfigMapper.update(null, update);
            log.info("更新全局模型配置：id={}, keyChanged={}", existing.getId(), !apiKey.isEmpty());
        }
        return current();
    }

    /**
     * 测试连通性：拿表单里的 Key / 业务空间（留空回退数据库已保存的值）
     * 向百炼实时语音做一次真实 WSS 握手——与候选人面试走的链路完全一致。
     * 请求头鉴权失败时按同样规则用 api_key 查询参数重试一次（兼容临时 sk-ws- Key）。
     */
    public ModelConfigTestVO testConnection(ModelConfigTestDTO dto) {
        String apiKey = dto == null || dto.getApiKey() == null ? "" : dto.getApiKey().trim();
        String workspaceId = dto == null || dto.getWorkspaceId() == null ? "" : dto.getWorkspaceId().trim();
        ModelConfig existing = currentEntity();
        if (existing != null) {
            if (apiKey.isEmpty()) {
                try {
                    apiKey = cryptoUtil.decrypt(existing.getApiKeyCipher());
                } catch (RuntimeException e) {
                    return new ModelConfigTestVO(false, e.getMessage(), null);
                }
            }
            if (workspaceId.isEmpty() && existing.getWorkspaceId() != null) {
                workspaceId = existing.getWorkspaceId().trim();
            }
        }
        return testConnection(apiKey, workspaceId);
    }

    /**
     * 测试指定凭据连通性（管理端与用户端共用）：
     * 向百炼实时语音做一次真实 WSS 握手——与候选人面试走的链路完全一致。
     * 请求头鉴权失败时按同样规则用 api_key 查询参数重试一次（兼容临时 sk-ws- Key）。
     */
    public ModelConfigTestVO testConnection(String apiKey, String workspaceId) {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            return new ModelConfigTestVO(false, "请先填写 API Key（或先保存配置）", null);
        }
        apiKey = apiKey.trim();
        workspaceId = workspaceId == null ? "" : workspaceId.trim();
        if (!WORKSPACE_PATTERN.matcher(workspaceId).matches()) {
            return new ModelConfigTestVO(false, "业务空间 ID 格式不正确，应形如 ws-xxxxxxxx", null);
        }

        long start = System.currentTimeMillis();
        String error = handshake(apiKey, workspaceId, false);
        if (error != null) {
            String retryError = handshake(apiKey, workspaceId, true);
            if (retryError != null) {
                long cost = System.currentTimeMillis() - start;
                log.warn("模型连通性测试失败：workspace={}, error={}", workspaceId, error);
                return new ModelConfigTestVO(false, friendlyError(error), cost);
            }
        }
        long cost = System.currentTimeMillis() - start;
        log.info("模型连通性测试成功：workspace={}, cost={}ms", workspaceId, cost);
        return new ModelConfigTestVO(true, "连接成功：API Key、业务空间与实时语音模型均可用", cost);
    }

    /**
     * 解析面试实际使用的模型凭据：配置绑定了具体模型就用绑定的，否则用默认全局模型。
     * 供企业考试等服务端调用场景使用（解密后的 Key 只在服务端/考试凭据接口出现）。
     */
    public ResolvedModel resolveForConfig(VoiceInterviewConfig config) {
        ModelConfig target;
        if (config != null && config.getModelConfigId() != null) {
            target = modelConfigMapper.selectById(config.getModelConfigId());
            if (target == null || !ModelConfig.STATUS_ACTIVE.equals(target.getStatus())) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "面试配置绑定的模型未配置或已停用");
            }
        } else {
            target = modelConfigMapper.selectOne(new LambdaQueryWrapper<ModelConfig>()
                    .eq(ModelConfig::getProvider, ModelConfig.PROVIDER_ALIYUN)
                    .eq(ModelConfig::getStatus, ModelConfig.STATUS_ACTIVE)
                    .eq(ModelConfig::getIsDefault, true)
                    .last("LIMIT 1"));
            if (target == null) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "全局模型尚未配置，请联系管理员在管理端完成「API Key 配置」");
            }
        }
        String apiKey;
        try {
            apiKey = cryptoUtil.decrypt(target.getApiKeyCipher());
        } catch (RuntimeException e) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        if (apiKey.isBlank() || target.getWorkspaceId() == null || target.getWorkspaceId().isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "全局模型配置不完整（缺少 API Key 或业务空间 ID），请联系管理员");
        }
        return new ResolvedModel(target.getId(), apiKey, target.getWorkspaceId().trim());
    }

    /** 服务端内部使用的模型凭据（含明文 Key，禁止直接返回给管理端页面） */
    public record ResolvedModel(Long modelConfigId, String apiKey, String workspaceId) {
    }

    // ==================== 内部工具 ====================

    /** 当前生效的全局模型配置：优先默认配置，其次最新一条（任何状态，便于页面回显后修复） */
    private ModelConfig currentEntity() {
        return modelConfigMapper.selectOne(new LambdaQueryWrapper<ModelConfig>()
                .eq(ModelConfig::getProvider, ModelConfig.PROVIDER_ALIYUN)
                .orderByDesc(ModelConfig::getIsDefault)
                .orderByDesc(ModelConfig::getId)
                .last("LIMIT 1"));
    }

    private ModelConfigVO toVO(ModelConfig c) {
        return new ModelConfigVO(
                c.getId(),
                c.getProvider(),
                c.getKeyMask(),
                c.getWorkspaceId(),
                c.getStatus(),
                c.getIsDefault(),
                c.getLastUsedAt(),
                c.getUpdateTime());
    }

    private String labelOf(ModelConfig config) {
        String mask = config.getKeyMask() == null ? "未命名" : config.getKeyMask();
        return Boolean.TRUE.equals(config.getIsDefault()) ? mask + "（默认）" : mask;
    }

    /** 脱敏：保留前 3 位与后 4 位，如 sk-****3f2a */
    private String maskOf(String apiKey) {
        if (apiKey.length() <= 8) {
            return "****" + apiKey.substring(Math.max(0, apiKey.length() - 2));
        }
        return apiKey.substring(0, 3) + "****" + apiKey.substring(apiKey.length() - 4);
    }

    /**
     * 与百炼实时语音建一次 WSS 握手。成功返回 null，失败返回错误描述。
     * 只握手、不发送会话指令，握手通过即说明 Key 与业务空间有效、可访问实时语音服务。
     */
    private String handshake(String apiKey, String workspaceId, boolean useQueryKey) {
        String url = "wss://" + workspaceId + "." + BASE_HOST + "/api-ws/v1/realtime?model="
                + URLEncoder.encode(REALTIME_MODEL, StandardCharsets.UTF_8);
        if (useQueryKey) {
            url += "&api_key=" + URLEncoder.encode(apiKey, StandardCharsets.UTF_8);
        }
        WebSocket.Builder builder = WS_CLIENT.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(8));
        if (!useQueryKey) {
            builder.header("Authorization", "Bearer " + apiKey);
        }
        CompletableFuture<WebSocket> future = builder.buildAsync(URI.create(url), new WebSocket.Listener() {
            @Override
            public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                webSocket.request(1);
                return null;
            }
        });
        try {
            WebSocket ws = future.get(10, TimeUnit.SECONDS);
            ws.sendClose(WebSocket.NORMAL_CLOSURE, "test done").exceptionally(e -> null);
            return null;
        } catch (TimeoutException e) {
            future.cancel(true);
            return "连接超时（10 秒内未完成握手）";
        } catch (ExecutionException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            return "握手失败：" + rootMessage(cause);
        } catch (Exception e) {
            return "握手失败：" + rootMessage(e);
        }
    }

    private String rootMessage(Throwable t) {
        Throwable cur = t;
        String msg = null;
        while (cur != null) {
            if (cur.getMessage() != null && !cur.getMessage().isBlank()) {
                msg = cur.getMessage();
            }
            cur = cur.getCause();
        }
        return msg != null ? msg : t.getClass().getSimpleName();
    }

    private String friendlyError(String raw) {
        String text = raw == null ? "" : raw;
        if (text.contains("401")) {
            return "API Key 无效或已过期（401），请检查是否完整复制";
        }
        if (text.contains("403")) {
            return "API Key 无权访问该业务空间或实时语音模型（403）";
        }
        if (text.contains("404")) {
            return "业务空间 ID 或实时语音模型不存在（404），请核对业务空间 ID";
        }
        if (text.contains("超时")) {
            return text;
        }
        if (text.contains("UnknownHost") || text.contains("无法解析") || text.contains("unsuccessful")) {
            return "无法连接百炼服务：" + text + "（请检查业务空间 ID 与本机网络）";
        }
        return "连接失败：" + text;
    }
}