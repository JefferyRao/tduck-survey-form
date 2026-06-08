package com.tduck.cloud.ai.provider;

import cn.hutool.core.util.StrUtil;
import com.tduck.cloud.common.util.JsonUtils;
import com.tduck.cloud.common.util.SpringContextUtils;
import com.tduck.cloud.envconfig.constant.ConfigConstants;
import com.tduck.cloud.envconfig.service.SysEnvConfigService;
import lombok.extern.slf4j.Slf4j;

/**
 * AI Provider 工厂
 * 从数据库读取配置，创建对应的 Provider 实例
 */
@Slf4j
public class AiProviderFactory {

    private static volatile AiProvider currentProvider;
    private static volatile AiProviderConfig currentConfig;

    /**
     * 获取当前 Provider 实例
     */
    public static AiProvider getProvider() {
        if (currentProvider == null) {
            synchronized (AiProviderFactory.class) {
                if (currentProvider == null) {
                    currentProvider = buildProvider();
                }
            }
        }
        return currentProvider;
    }

    /**
     * 获取当前配置
     */
    public static AiProviderConfig getConfig() {
        if (currentConfig == null) {
            synchronized (AiProviderFactory.class) {
                if (currentConfig == null) {
                    currentConfig = loadConfig();
                }
            }
        }
        return currentConfig;
    }

    /**
     * 刷新 Provider（配置变更时调用）
     */
    public static synchronized void refresh() {
        currentConfig = null;
        currentProvider = null;
    }

    /**
     * 测试连接
     */
    public static boolean testConnection(AiProviderConfig config) {
        AiProvider provider = createProvider(config);
        return provider.testConnection();
    }

    private static AiProvider buildProvider() {
        AiProviderConfig config = loadConfig();
        if (config == null || !config.isEnabled()) {
            return null;
        }
        return createProvider(config);
    }

    private static AiProvider createProvider(AiProviderConfig config) {
        AiProviderEnum providerEnum = AiProviderEnum.fromCode(config.getProviderType());
        switch (providerEnum) {
            case OPENAI:
                return new OpenAiProvider(config);
            case DEEPSEEK:
            case CUSTOM:
            default:
                return new DeepSeekProvider(config);
        }
    }

    private static AiProviderConfig loadConfig() {
        try {
            // 优先读取新配置
            String configJson = SpringContextUtils.getBean(SysEnvConfigService.class)
                    .getValueByKey(ConfigConstants.AI_PROVIDER_CONFIG);
            if (StrUtil.isNotBlank(configJson)) {
                return JsonUtils.jsonToObj(configJson, AiProviderConfig.class);
            }
            // 兼容旧配置
            String oldConfigJson = SpringContextUtils.getBean(SysEnvConfigService.class)
                    .getValueByKey(ConfigConstants.DEEP_SEEK_ENV_CONFIG);
            if (StrUtil.isNotBlank(oldConfigJson)) {
                return JsonUtils.jsonToObj(oldConfigJson, AiProviderConfig.class);
            }
        } catch (Exception e) {
            log.error("Failed to load AI provider config", e);
        }
        return null;
    }
}
