package com.tduck.cloud.ai.controller;

import com.tduck.cloud.ai.config.AiConfiguration;
import com.tduck.cloud.ai.provider.AiProviderConfig;
import com.tduck.cloud.ai.provider.AiProviderFactory;
import com.tduck.cloud.common.util.JsonUtils;
import com.tduck.cloud.common.util.Result;
import com.tduck.cloud.envconfig.constant.ConfigConstants;
import com.tduck.cloud.envconfig.entity.SysEnvConfigEntity;
import com.tduck.cloud.envconfig.service.SysEnvConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * AI 设置接口
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/sys/config/ai")
public class AiSettingsController {

    private final SysEnvConfigService sysEnvConfigService;

    /**
     * 获取 AI 配置
     */
    @GetMapping
    public Result<AiProviderConfig> getConfig() {
        AiProviderConfig config = AiProviderFactory.getConfig();
        if (config == null) {
            return Result.success(new AiProviderConfig());
        }
        // 掩码处理 API Key
        AiProviderConfig masked = new AiProviderConfig();
        masked.setProviderType(config.getProviderType());
        masked.setBaseUrl(config.getBaseUrl());
        masked.setModelName(config.getModelName());
        masked.setEnabled(config.isEnabled());
        masked.setTimeout(config.getTimeout());
        if (config.getApiKey() != null && config.getApiKey().length() > 8) {
            masked.setApiKey(config.getApiKey().substring(0, 4) + "***" + config.getApiKey().substring(config.getApiKey().length() - 4));
        } else {
            masked.setApiKey("");
        }
        return Result.success(masked);
    }

    /**
     * 保存 AI 配置
     */
    @PostMapping
    public Result<Void> saveConfig(@RequestBody AiProviderConfig config) {
        SysEnvConfigEntity entity = sysEnvConfigService.getByKey(ConfigConstants.AI_PROVIDER_CONFIG);
        if (entity == null) {
            entity = new SysEnvConfigEntity();
            entity.setEnvKey(ConfigConstants.AI_PROVIDER_CONFIG);
        }
        entity.setEnvValue(JsonUtils.jsonToMap(JsonUtils.objToJson(config)));
        sysEnvConfigService.saveConfig(entity);
        // 刷新 Provider
        AiProviderFactory.refresh();
        AiConfiguration.refresh();
        return Result.success();
    }

    /**
     * 测试连接
     */
    @PostMapping("/test")
    public Result<Boolean> testConnection(@RequestBody AiProviderConfig config) {
        boolean success = AiProviderFactory.testConnection(config);
        if (success) {
            return Result.success(true, "连接成功");
        }
        return Result.failed("连接失败，请检查配置");
    }
}
