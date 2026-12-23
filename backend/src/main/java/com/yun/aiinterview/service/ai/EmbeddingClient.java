package com.yun.aiinterview.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.pojo.dto.ModelEndpointConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * OpenAI 兼容的 /embeddings 客户端。
 * 配置全部来自前端，后端不持有任何默认 Key 或厂商绑定。
 */
@Component
@Slf4j
public class EmbeddingClient {

    /** 单次请求的文本条数上限（DashScope 限制 batch <= 10） */
    private static final int MAX_BATCH_SIZE = 10;
    /** pgvector 表当前只支持 1024 维 */
    private static final int SUPPORTED_DIMENSION = 1024;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .build();
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 批量向量化，保持入参顺序返回 */
    public List<float[]> embed(ModelEndpointConfig config, List<String> texts) {
        List<float[]> vectors = new ArrayList<>(texts.size());
        for (int start = 0; start < texts.size(); start += MAX_BATCH_SIZE) {
            int end = Math.min(start + MAX_BATCH_SIZE, texts.size());
            vectors.addAll(embedBatch(config, texts.subList(start, end)));
        }
        return vectors;
    }

    /** 单条向量化（检索时对问题编码） */
    public float[] embedOne(ModelEndpointConfig config, String text) {
        List<float[]> result = embedBatch(config, List.of(text));
        if (result.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "嵌入模型未返回向量");
        }
        return result.get(0);
    }

    private List<float[]> embedBatch(ModelEndpointConfig config, List<String> texts) {
        if (texts.isEmpty()) {
            return List.of();
        }
        if (!config.isComplete()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "缺少嵌入模型配置：请传入 baseUrl、apiKey、model");
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", config.trimmedModel());
        body.put("input", texts);
        body.put("dimensions", config.dimensionOrDefault());
        body.put("encoding_format", "float");

        HttpRequest request;
        try {
            request = HttpRequest.newBuilder()
                    .uri(URI.create(config.joinUrl("/embeddings")))
                    .timeout(Duration.ofSeconds(60))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + config.trimmedApiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
        } catch (Exception e) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "嵌入模型地址不合法：" + e.getMessage());
        }

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY,
                    "嵌入模型请求失败：" + (e.getMessage() == null ? "网络异常" : e.getMessage()));
        }

        if (response.statusCode() / 100 != 2) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY,
                    "嵌入模型请求失败 (" + response.statusCode() + ")：" + brief(response.body()));
        }

        try {
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode data = root.path("data");
            if (!data.isArray() || data.isEmpty()) {
                throw new BusinessException(HttpStatus.BAD_GATEWAY, "嵌入模型返回数据为空");
            }
            float[][] ordered = new float[data.size()][];
            for (JsonNode item : data) {
                int index = item.path("index").asInt(ordered.length - 1);
                JsonNode embedding = item.path("embedding");
                float[] vector = new float[embedding.size()];
                for (int i = 0; i < embedding.size(); i++) {
                    vector[i] = (float) embedding.get(i).asDouble();
                }
                assertDimension(vector);
                if (index >= 0 && index < ordered.length) {
                    ordered[index] = vector;
                }
            }
            List<float[]> result = new ArrayList<>(ordered.length);
            for (float[] vector : ordered) {
                if (vector != null) {
                    result.add(vector);
                }
            }
            return result;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "嵌入模型响应解析失败：" + e.getMessage());
        }
    }

    private void assertDimension(float[] vector) {
        if (vector.length != SUPPORTED_DIMENSION) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "嵌入向量维度为 " + vector.length + "，当前仅支持 " + SUPPORTED_DIMENSION + " 维");
        }
    }

    /** pgvector 字面量：[0.1,0.2,...] */
    public static String vectorLiteral(float[] vector) {
        StringBuilder sb = new StringBuilder(vector.length * 8 + 2);
        sb.append('[');
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(vector[i]);
        }
        return sb.append(']').toString();
    }

    private String brief(String body) {
        if (body == null) {
            return "";
        }
        String trimmed = body.trim();
        return trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed;
    }
}