package com.yun.aiinterview.pojo.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

/**
 * 前端传入的模型端点配置（OpenAI 兼容协议）。
 * 后端只做代理：不落库、不写默认值、不读环境变量。
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ModelEndpointConfig {

    /** 形如 https://dashscope.aliyuncs.com/compatible-mode/v1 */
    private String baseUrl;
    /** 用户自己的 API Key */
    private String apiKey;
    /** 模型名称 */
    private String model;
    /** 嵌入模型维度，仅嵌入模型用，默认 1024 */
    private Integer dimensions;

    /** 三个必填项是否齐全 */
    public boolean isComplete() {
        return notBlank(baseUrl) && notBlank(apiKey) && notBlank(model);
    }

    public String trimmedBaseUrl() {
        return baseUrl == null ? "" : baseUrl.trim();
    }

    public String trimmedApiKey() {
        return apiKey == null ? "" : apiKey.trim();
    }

    public String trimmedModel() {
        return model == null ? "" : model.trim();
    }

    public int dimensionOrDefault() {
        return dimensions == null || dimensions <= 0 ? 1024 : dimensions;
    }

    /** 拼接 OpenAI 兼容子路径，已包含该后缀时不再重复追加 */
    public String joinUrl(String path) {
        String normalized = trimmedBaseUrl().replaceAll("/+$", "");
        String suffix = path.startsWith("/") ? path : "/" + path;
        return normalized.endsWith(suffix) ? normalized : normalized + suffix;
    }

    private static boolean notBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }
}