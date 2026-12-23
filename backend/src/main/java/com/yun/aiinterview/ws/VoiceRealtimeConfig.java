package com.yun.aiinterview.ws;

import com.yun.aiinterview.utils.JwtUtil;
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
 * 握手阶段用 URL 上的 token 做鉴权（浏览器 WebSocket 无法自定义请求头）。
 */
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
@Slf4j
public class VoiceRealtimeConfig implements WebSocketConfigurer {

    public static final String PATH = "/api/voice/stream";
    private static final String ATTR_USER_ID = "userId";

    private final VoiceRealtimeHandler voiceRealtimeHandler;
    private final JwtUtil jwtUtil;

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
                .addInterceptors(new JwtHandshakeInterceptor())
                .setAllowedOriginPatterns("*");
    }

    /** 从 ?token= 解析登录态，解析失败直接拒绝握手 */
    private class JwtHandshakeInterceptor implements HandshakeInterceptor {

        @Override
        public boolean beforeHandshake(ServerHttpRequest request,
                                       ServerHttpResponse response,
                                       WebSocketHandler wsHandler,
                                       Map<String, Object> attributes) {
            String token = UriComponentsBuilder.fromUri(request.getURI())
                    .build()
                    .getQueryParams()
                    .getFirst("token");
            Long userId = token == null || token.isBlank() ? null : jwtUtil.parseUserId(token);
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
}