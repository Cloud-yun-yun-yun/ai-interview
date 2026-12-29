package com.yun.aiinterview.ws;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yun.aiinterview.entity.InterviewRecord;
import com.yun.aiinterview.entity.UserModelConfig;
import com.yun.aiinterview.mapper.InterviewRecordMapper;
import com.yun.aiinterview.mapper.UserModelConfigMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;

/**
 * 语音面试 WebSocket 配置（原生 Spring WebSocket，未使用 STOMP / Netty）。
 *
 * 浏览器 <-> 本服务 /api/voice/stream <-> 千问 Omni Realtime
 * 用户端已去掉登录，握手 token 有两种合法来源：
 *   1. 自助面试：浏览器保存的 X-Client-Token（user_model_config.access_token）；
 *   2. 企业面试：考试会话 sessionId（interview_record.session_id，进入会话时由服务端签发，含随机 UUID）。
 */
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
@Slf4j
public class VoiceRealtimeConfig implements WebSocketConfigurer {

    public static final String PATH = "/api/voice/stream";
    private static final String ATTR_USER_ID = "userId";

    private final VoiceRealtimeHandler voiceRealtimeHandler;
    private final UserModelConfigMapper userModelConfigMapper;
    private final InterviewRecordMapper interviewRecordMapper;

    /** 语音帧（base64 音频）较大，放宽 Tomcat WebSocket 缓冲区 */
    @Bean
    public ServletServerContainerFactoryBean webSocketContainer() {
        ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
        container.setMaxTextMessageBufferSize(4 * 1024 * 1024);
        container.setMaxBinaryMessageBufferSize(4 * 1024 * 1024);
        container.setMaxSessionIdleTimeout(30 * 60 * 1000L);
        return container;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(voiceRealtimeHandler, PATH)
                .addInterceptors(new ClientHandshakeInterceptor())
                .setAllowedOriginPatterns("*");
    }

    /** 从 ?token= 解析客户端身份（自助 client token 或企业考试 sessionId），解析失败直接拒绝握手 */
    private class ClientHandshakeInterceptor implements HandshakeInterceptor {

        @Override
        public boolean beforeHandshake(ServerHttpRequest request,
                                       ServerHttpResponse response,
                                       WebSocketHandler wsHandler,
                                       Map<String, Object> attributes) {
            String token = UriComponentsBuilder.fromUri(request.getURI())
                    .build()
                    .getQueryParams()
                    .getFirst("token");
            Long userId = resolveIdentity(token);
            if (userId == null) {
                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                log.warn("语音 WebSocket 握手被拒绝：token 无效");
                return false;
            }
            attributes.put(ATTR_USER_ID, userId);
            return true;
        }

        @Override
        public void afterHandshake(ServerHttpRequest request,
                                   ServerHttpResponse response,
                                   WebSocketHandler wsHandler,
                                   Exception exception) {
        }
    }

    private Long resolveIdentity(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String value = token.trim();
        UserModelConfig config = userModelConfigMapper.selectOne(
                new LambdaQueryWrapper<UserModelConfig>().eq(UserModelConfig::getAccessToken, value));
        if (config != null) {
            return config.getId();
        }
        InterviewRecord record = interviewRecordMapper.selectOne(
                new LambdaQueryWrapper<InterviewRecord>().eq(InterviewRecord::getSessionId, value));
        if (record != null) {
            return record.getAppointmentId() == null ? 0L : record.getAppointmentId();
        }
        return null;
    }
}