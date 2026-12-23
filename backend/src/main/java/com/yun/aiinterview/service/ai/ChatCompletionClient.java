package com.yun.aiinterview.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.pojo.dto.ModelEndpointConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * OpenAI 兼容的 /chat/completions 流式客户端。
 * 只做代理转发：厂商、Base URL、Key、模型名全部由前端传入。
 */
@Component
@Slf4j
public class ChatCompletionClient {

    private static final double TEMPERATURE = 0.6;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .build();
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 流式对话，增量回调 onDelta，返回完整正文。
     */
    public String stream(ModelEndpointConfig config,
                         List<Map<String, String>> messages,
                         Consumer<String> onDelta) {
        if (!config.isComplete()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "缺少聊天模型配置：请传入 baseUrl、apiKey、model");
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", config.trimmedModel());
        body.put("messages", messages);
        body.put("stream", true);
        body.put("temperature", TEMPERATURE);

        HttpRequest request;
        try {
            request = HttpRequest.newBuilder()
                    .uri(URI.create(config.joinUrl("/chat/completions")))
                    .timeout(Duration.ofMinutes(5))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + config.trimmedApiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
        } catch (Exception e) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "聊天模型地址不合法：" + e.getMessage());
        }

        HttpResponse<InputStream> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (Exception e) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY,
                    "聊天模型请求失败：" + (e.getMessage() == null ? "网络异常" : e.getMessage()));
        }

        if (response.statusCode() / 100 != 2) {
            String detail = readAll(response.body());
            throw new BusinessException(HttpStatus.BAD_GATEWAY,
                    "聊天模型请求失败 (" + response.statusCode() + ")：" + extractError(detail, response.statusCode()));
        }

        StringBuilder full = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || !line.startsWith("data:")) {
                    continue;
                }
                String payload = line.substring(5).trim();
                if (payload.isEmpty()) {
                    continue;
                }
                if ("[DONE]".equals(payload)) {
                    break;
                }
                String inlineError = extractInlineError(payload);
                if (inlineError != null) {
                    throw new BusinessException(HttpStatus.BAD_GATEWAY, "聊天模型返回错误：" + inlineError);
                }
                String chunk = extractContent(payload);
                if (chunk != null && !chunk.isEmpty()) {
                    full.append(chunk);
                    onDelta.accept(chunk);
                }
            }
        } catch (Exception e) {
            if (full.length() == 0) {
                throw new BusinessException(HttpStatus.BAD_GATEWAY, "聊天模型流式读取失败：" + e.getMessage());
            }
            log.warn("聊天模型流式中断，返回已收到的部分内容: {}", e.getMessage());
        }
        return full.toString();
    }

    /** 有些厂商会把错误写在 200 的 SSE 流里，这里显式捞出来，避免静默返回空回答 */
    private String extractInlineError(String payload) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            JsonNode error = root.path("error");
            if (!error.isMissingNode() && !error.isNull()) {
                String message = error.path("message").asText("");
                return message.isBlank() ? error.toString() : message;
            }
            if (root.hasNonNull("code") && root.hasNonNull("message") && !root.has("choices")) {
                return root.get("code").asText("") + " " + root.get("message").asText("");
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private String extractContent(String payload) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            JsonNode choices = root.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                return null;
            }
            JsonNode choice = choices.get(0);
            JsonNode content = choice.path("delta").path("content");
            if (content.isMissingNode() || content.isNull()) {
                content = choice.path("message").path("content");
            }
            if (content.isTextual()) {
                return content.asText();
            }
            if (content.isArray()) {
                StringBuilder sb = new StringBuilder();
                for (JsonNode part : content) {
                    if (part.hasNonNull("text")) {
                        sb.append(part.get("text").asText());
                    }
                }
                return sb.toString();
            }
            return null;
        } catch (Exception e) {
            // 心跳行、非 JSON 行直接忽略
            return null;
        }
    }

    private String extractError(String body, int status) {
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode message = root.path("error").path("message");
            if (message.isTextual() && !message.asText().isBlank()) {
                return message.asText();
            }
            JsonNode msg = root.path("message");
            if (msg.isTextual() && !msg.asText().isBlank()) {
                return msg.asText();
            }
        } catch (Exception ignored) {
            // 非 JSON 响应
        }
        String trimmed = body == null ? "" : body.trim();
        if (trimmed.isEmpty()) {
            return "HTTP " + status;
        }
        return trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed;
    }

    private String readAll(InputStream inputStream) {
        try (InputStream in = inputStream) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }
}