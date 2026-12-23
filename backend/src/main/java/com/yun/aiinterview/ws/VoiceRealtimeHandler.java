package com.yun.aiinterview.ws;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.websocket.ContainerProvider;
import jakarta.websocket.WebSocketContainer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.WebSocketClient;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * 语音面试 WSS 中转（原生 Spring WebSocket）。
 *
 * 浏览器 <-> 本服务 <-> 千问 Omni Realtime：
 * 本层只做鉴权、注入提示词、音频/文本双向转发、心跳与成对断连；
 * 不落库、不存音频、不做断点恢复，每场面试一条新连接。
 */
@Component
@Slf4j
public class VoiceRealtimeHandler extends AbstractWebSocketHandler {

    /** 阿里云百炼实时语音固定域名后缀，业务空间 ID 由前端传入 */
    private static final String BASE_HOST = "cn-beijing.maas.aliyuncs.com";
    /** 服务端 ping 间隔；连续两个周期无活动判定前端断连 */
    private static final long HEARTBEAT_MS = 15_000L;
    private static final long CLIENT_TIMEOUT_MS = 32_000L;
    /** commit 之后等 committed 事件的兜底时长 */
    private static final long COMMIT_FALLBACK_MS = 1_200L;
    private static final String OPENING_TEXT = "请开始面试，先提第一个问题。";
    private static final int MAX_BUFFER = 4 * 1024 * 1024;
    private static final Pattern WORKSPACE_ID_PATTERN = Pattern.compile("^[A-Za-z0-9-]+$");

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2,
            Thread.ofVirtual().name("voice-scheduler-", 0).factory());
    private final WebSocketClient upstreamClient;
    private final Map<String, Bridge> bridges = new ConcurrentHashMap<>();

    public VoiceRealtimeHandler() {
        WebSocketContainer container = ContainerProvider.getWebSocketContainer();
        container.setDefaultMaxTextMessageBufferSize(MAX_BUFFER);
        container.setDefaultMaxBinaryMessageBufferSize(MAX_BUFFER);
        this.upstreamClient = new StandardWebSocketClient(container);
    }

    // ==================== 客户端连接生命周期 ====================

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Long userId = (Long) session.getAttributes().get("userId");
        Bridge bridge = new Bridge(session, userId == null ? 0L : userId);
        bridges.put(session.getId(), bridge);
        log.info("[voice] 前端已连接 sessionId={}, user={}", session.getId(), userId);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        Bridge bridge = bridges.get(session.getId());
        if (bridge != null) {
            bridge.onClientText(message.getPayload());
        }
    }

    /** 兼容二进制音频帧（React 前端直接发 ArrayBuffer），与 text 版 audio 字段等价 */
    @Override
    protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) {
        Bridge bridge = bridges.get(session.getId());
        if (bridge != null) {
            bridge.onClientBinary(message.getPayload());
        }
    }

    @Override
    protected void handlePongMessage(WebSocketSession session, PongMessage message) {
        Bridge bridge = bridges.get(session.getId());
        if (bridge != null) {
            bridge.markAlive();
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        Bridge bridge = bridges.get(session.getId());
        if (bridge != null) {
            bridge.onClientError(exception);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Bridge bridge = bridges.remove(session.getId());
        if (bridge != null) {
            bridge.dispose("client closed " + status);
        }
    }

    // ==================== 单场面试的桥接逻辑 ====================

    private final class Bridge {

        private final WebSocketSession client;
        private final long userId;
        private final ScheduledFuture<?> heartbeat;
        private volatile long lastClientActivity = System.currentTimeMillis();

        private volatile WebSocketSession upstream;
        private volatile boolean upstreamFailed;
        private volatile boolean disposed;
        private volatile boolean started;
        private volatile boolean ready;

        private String workspaceId = "";
        private String model = "";
        private String voice = "";
        private String instructions = "";

        /** 文本模式去重：同一轮回复里 audio_transcript 与 text 只取一种 */
        private String textMode = "";
        private boolean responseRequested;
        private boolean audioDoneSent;
        private int sessionRetry;
        private ScheduledFuture<?> commitFallback;

        private Bridge(WebSocketSession client, long userId) {
            this.client = client;
            this.userId = userId;
            this.heartbeat = scheduler.scheduleAtFixedRate(
                    this::checkAlive, HEARTBEAT_MS, HEARTBEAT_MS, TimeUnit.MILLISECONDS);
        }

        private void markAlive() {
            lastClientActivity = System.currentTimeMillis();
        }

        /** 心跳：前端两个周期没有任何上行，就同时断掉云端与前端 */
        private void checkAlive() {
            if (disposed) {
                return;
            }
            if (System.currentTimeMillis() - lastClientActivity > CLIENT_TIMEOUT_MS) {
                log.warn("[voice] 前端心跳超时，关闭两端连接 user={}", userId);
                dispose("client heartbeat timeout");
                closeQuietly(client, CloseStatus.SESSION_NOT_RELIABLE);
                return;
            }
            try {
                synchronized (client) {
                    if (client.isOpen()) {
                        client.sendMessage(new PingMessage());
                    }
                }
            } catch (Exception e) {
                log.debug("[voice] 心跳发送失败: {}", e.getMessage());
            }
        }

        // ---------- 前端 -> 后端 ----------

        private void onClientText(String raw) {
            markAlive();
            if (disposed) {
                return;
            }
            JsonNode event;
            try {
                event = objectMapper.readTree(raw);
            } catch (Exception e) {
                return;
            }
            switch (text(event, "type")) {
                case "start" -> start(event);
                case "audio" -> appendAudio(text(event, "audio"));
                case "commit" -> commitAudio();
                case "cancel" -> cancelResponse();
                case "stop" -> {
                    dispose("client stop");
                    closeQuietly(client, CloseStatus.NORMAL);
                }
                case "ping" -> sendJson(Map.of("type", "pong"));
                default -> {
                }
            }
        }

        /** 一块 16kHz PCM16 的 base64 音频，直接追加到云端音频缓冲区 */
        private void appendAudio(String base64) {
            if (disposed || !ready || upstream == null || base64.isEmpty()) {
                return;
            }
            Map<String, Object> event = new LinkedHashMap<>();
            event.put("type", "input_audio_buffer.append");
            event.put("audio", base64);
            sendUpstream(event);
        }

        /** 二进制帧音频：转 base64 后与 text 版走同一条通道 */
        private void onClientBinary(ByteBuffer payload) {
            markAlive();
            if (disposed || !ready || upstream == null) {
                return;
            }
            byte[] bytes = new byte[payload.remaining()];
            payload.get(bytes);
            if (bytes.length == 0) {
                return;
            }
            appendAudio(Base64.getEncoder().encodeToString(bytes));
        }

        private void onClientError(Throwable error) {
            log.warn("[voice] 前端连接异常 user={}: {}", userId, error.getMessage());
            dispose("client error");
        }

        private void start(JsonNode payload) {
            if (started) {
                return;
            }
            String apiKey = text(payload, "apiKey");
            String wsId = text(payload, "workspaceId");
            String modelName = text(payload, "model");
            String voiceName = text(payload, "voice");
            String instructionsText = payload.path("instructions").asText("");

            if (apiKey.isEmpty() || wsId.isEmpty() || modelName.isEmpty() || voiceName.isEmpty()) {
                String missing = (apiKey.isEmpty() ? "apiKey " : "")
                        + (wsId.isEmpty() ? "workspaceId " : "")
                        + (modelName.isEmpty() ? "model " : "")
                        + (voiceName.isEmpty() ? "voice" : "");
                sendJson(Map.of("type", "error", "message", "缺少语音模型配置：" + missing.trim()));
                return;
            }
            if (!WORKSPACE_ID_PATTERN.matcher(wsId).matches()) {
                sendJson(Map.of("type", "error", "message", "业务空间 ID 格式不正确，应形如 ws-xxxxxxxx"));
                return;
            }

            this.workspaceId = wsId;
            this.model = modelName;
            this.voice = voiceName;
            this.instructions = instructionsText;
            this.started = true;

            log.info("[voice] 建立云端连接 user={} workspace={} model={} voice={}",
                    userId, workspaceId, model, voice);
            connectUpstream(apiKey, false);
        }

        // ---------- 云端连接 ----------

        private void connectUpstream(String apiKey, boolean useQueryKey) {
            if (disposed) {
                return;
            }
            String url = "wss://" + workspaceId + "." + BASE_HOST + "/api-ws/v1/realtime?model="
                    + URLEncoder.encode(model, StandardCharsets.UTF_8);
            if (useQueryKey) {
                url += "&api_key=" + URLEncoder.encode(apiKey, StandardCharsets.UTF_8);
            }

            WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
            if (!useQueryKey) {
                headers.add("Authorization", "Bearer " + apiKey);
            }

            try {
                upstreamClient.execute(new UpstreamHandler(this), headers, URI.create(url))
                        .whenComplete((session, error) -> {
                            if (disposed) {
                                closeQuietly(session, CloseStatus.NORMAL);
                                return;
                            }
                            if (error != null) {
                                handleUpstreamFailure(error, apiKey, useQueryKey);
                                return;
                            }
                            this.upstream = session;
                            log.info("[voice] 云端连接已建立 user={}", userId);
                        });
            } catch (Exception e) {
                handleUpstreamFailure(e, apiKey, useQueryKey);
            }
        }

        /**
         * 长期 Key 走 Authorization 头，临时 sk-ws- Key 只认 api_key 查询参数：
         * 头鉴权失败时用查询参数重试一次。
         */
        private void handleUpstreamFailure(Throwable error, String apiKey, boolean useQueryKey) {
            String message = error == null ? "未知错误" : String.valueOf(error.getMessage());
            Throwable cause = error == null ? null : error.getCause();
            if (cause != null && cause.getMessage() != null) {
                message = message + " " + cause.getMessage();
            }
            if (!useQueryKey) {
                log.warn("[voice] 请求头鉴权失败，改用 api_key 查询参数重试：{}", message);
                connectUpstream(apiKey, true);
                return;
            }
            log.warn("[voice] 云端连接失败: {}", message);
            fail("连接云端语音服务失败：" + message);
        }

        private void onUpstreamText(String raw) {
            JsonNode event;
            try {
                event = objectMapper.readTree(raw);
            } catch (Exception e) {
                return;
            }
            switch (text(event, "type")) {
                case "session.created" -> sendSessionUpdate();
                case "session.updated" -> onReady();
                case "error" -> {
                    String message = text(event.path("error"), "message");
                    if (message.isEmpty()) {
                        message = "云端返回错误";
                    }
                    if (sessionRetry == 0 && message.toLowerCase().contains("session")) {
                        sessionRetry = 1;
                        log.warn("[voice] session.update 被拒绝，降级为最小配置重试: {}", message);
                        sendMinimalSessionUpdate();
                    } else {
                        log.warn("[voice] 云端错误: {}", message);
                        sendJson(Map.of("type", "error", "message", message));
                    }
                }
                case "input_audio_buffer.committed" -> requestResponse();
                case "response.created" -> {
                    audioDoneSent = false;
                    textMode = "";
                    sendJson(Map.of("type", "assistant-start"));
                }
                case "response.audio.delta" -> {
                    String delta = text(event, "delta");
                    if (!delta.isEmpty()) {
                        sendJson(Map.of("type", "audio", "delta", delta));
                    }
                }
                case "response.audio_transcript.delta" -> {
                    if (!"text".equals(textMode)) {
                        textMode = "audio_transcript";
                        sendJson(Map.of("type", "assistant-text", "delta", text(event, "delta")));
                    }
                }
                case "response.text.delta" -> {
                    if (!"audio_transcript".equals(textMode)) {
                        textMode = "text";
                        sendJson(Map.of("type", "assistant-text", "delta", text(event, "delta")));
                    }
                }
                case "conversation.item.input_audio_transcription.completed" -> {
                    String transcript = text(event, "transcript");
                    if (!transcript.isEmpty()) {
                        sendJson(Map.of("type", "user-text", "text", transcript));
                    }
                }
                case "response.audio.done", "response.done" -> {
                    if (!audioDoneSent) {
                        audioDoneSent = true;
                        sendJson(Map.of("type", "audio-done"));
                    }
                }
                default -> {
                }
            }
        }

        private void sendSessionUpdate() {
            Map<String, Object> session = new LinkedHashMap<>();
            session.put("modalities", List.of("text", "audio"));
            session.put("instructions", instructions == null ? "" : instructions);
            session.put("voice", voice);
            session.put("audio", Map.of(
                    "input", Map.of("format", Map.of(
                            "type", "pcm", "sample_rate", 16000, "sample_format", "s16le", "channels", 1)),
                    "output", Map.of("format", Map.of("type", "pcm", "sample_rate", 24000), "voice", voice)));
            session.put("input_audio_transcription", Map.of("model", "qwen3-asr-flash-realtime"));
            // Manual 模式：前端点一下结束才 commit，不用服务端 VAD
            session.put("turn_detection", null);
            sendUpstream(Map.of("type", "session.update", "session", session));
        }

        private void sendMinimalSessionUpdate() {
            Map<String, Object> session = new LinkedHashMap<>();
            session.put("modalities", List.of("text", "audio"));
            session.put("instructions", instructions == null ? "" : instructions);
            session.put("voice", voice);
            session.put("turn_detection", null);
            sendUpstream(Map.of("type", "session.update", "session", session));
        }

        private void onReady() {
            if (ready) {
                return;
            }
            ready = true;
            log.info("[voice] 会话就绪，开始面试 user={}", userId);
            sendJson(Map.of("type", "ready"));
            sendUpstream(Map.of(
                    "type", "conversation.item.create",
                    "item", Map.of(
                            "type", "message",
                            "role", "user",
                            "content", List.of(Map.of("type", "input_text", "text", OPENING_TEXT)))));
            sendUpstream(Map.of("type", "response.create"));
        }

        // ---------- 后端 -> 云端 ----------

        private void commitAudio() {
            if (!ready) {
                return;
            }
            responseRequested = false;
            audioDoneSent = false;
            sendUpstream(Map.of("type", "input_audio_buffer.commit"));
            sendJson(Map.of("type", "thinking"));
            cancelCommitFallback();
            commitFallback = scheduler.schedule(this::requestResponse,
                    COMMIT_FALLBACK_MS, TimeUnit.MILLISECONDS);
        }

        private void requestResponse() {
            if (!ready || responseRequested) {
                return;
            }
            responseRequested = true;
            audioDoneSent = false;
            cancelCommitFallback();
            sendUpstream(Map.of("type", "response.create"));
        }

        private void cancelResponse() {
            cancelCommitFallback();
            responseRequested = false;
            audioDoneSent = true;
            sendUpstream(Map.of("type", "response.cancel"));
        }

        private void cancelCommitFallback() {
            if (commitFallback != null) {
                commitFallback.cancel(false);
                commitFallback = null;
            }
        }

        // ---------- 收发与清理 ----------

        private void sendJson(Map<String, Object> payload) {
            try {
                synchronized (client) {
                    if (client.isOpen()) {
                        client.sendMessage(new TextMessage(objectMapper.writeValueAsString(payload)));
                    }
                }
            } catch (Exception e) {
                log.debug("[voice] 下发消息失败: {}", e.getMessage());
            }
        }

        private void sendUpstream(Map<String, Object> payload) {
            WebSocketSession session = upstream;
            if (session == null) {
                return;
            }
            try {
                synchronized (session) {
                    if (session.isOpen()) {
                        session.sendMessage(new TextMessage(objectMapper.writeValueAsString(payload)));
                    }
                }
            } catch (Exception e) {
                log.debug("[voice] 上行消息失败: {}", e.getMessage());
            }
        }

        private void fail(String message) {
            if (disposed || upstreamFailed) {
                return;
            }
            upstreamFailed = true;
            log.warn("[voice] 中转失败: {}", message);
            sendJson(Map.of("type", "error", "message", message));
            dispose("upstream failure");
            closeQuietly(client, CloseStatus.SERVER_ERROR);
        }

        private void dispose(String reason) {
            if (disposed) {
                return;
            }
            disposed = true;
            heartbeat.cancel(false);
            cancelCommitFallback();
            WebSocketSession session = upstream;
            upstream = null;
            closeQuietly(session, CloseStatus.NORMAL);
            log.info("[voice] 连接已释放：{} user={}", reason, userId);
        }
    }

    /** 云端连接的消息入口 */
    private final class UpstreamHandler extends TextWebSocketHandler {

        private final Bridge bridge;

        private UpstreamHandler(Bridge bridge) {
            this.bridge = bridge;
        }

        @Override
        protected void handleTextMessage(WebSocketSession session, TextMessage message) {
            bridge.onUpstreamText(message.getPayload());
        }

        @Override
        public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
            if (!bridge.disposed && bridge.upstream == session) {
                bridge.fail("云端语音连接已断开");
            }
        }

        @Override
        public void handleTransportError(WebSocketSession session, Throwable exception) {
            if (!bridge.disposed) {
                log.warn("[voice] 云端连接异常: {}", exception.getMessage());
            }
        }
    }

    private static void closeQuietly(WebSocketSession session, CloseStatus status) {
        if (session == null) {
            return;
        }
        try {
            synchronized (session) {
                if (session.isOpen()) {
                    session.close(status);
                }
            }
        } catch (Exception ignored) {
            // 忽略关闭异常
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node == null ? null : node.path(field);
        return value == null || value.isMissingNode() || value.isNull() ? "" : value.asText("").trim();
    }
}