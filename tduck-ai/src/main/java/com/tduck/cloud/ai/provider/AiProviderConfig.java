package com.tduck.cloud.ai.provider;

import lombok.Data;

/**
 * AI Provider 配置
 */
@Data
public class AiProviderConfig {
    /**
     * Provider 类型: deepseek, openai, custom
     */
    private String providerType;
    /**
     * API Base URL
     */
    private String baseUrl;
    /**
     * API Key
     */
    private String apiKey;
    /**
     * 模型名称
     */
    private String modelName;
    /**
     * 是否启用
     */
    private boolean enabled;
    /**
     * 请求超时(秒)
     */
    private int timeout = 60;
}
