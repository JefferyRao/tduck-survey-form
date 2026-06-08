package com.tduck.cloud.ai.provider;

import cn.hutool.ai.AIServiceFactory;
import cn.hutool.ai.ModelName;
import cn.hutool.ai.Models;
import cn.hutool.ai.core.AIConfig;
import cn.hutool.ai.core.AIConfigBuilder;
import cn.hutool.ai.core.AIService;
import cn.hutool.ai.core.Message;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;
import com.tduck.cloud.ai.vo.AiChatResult;
import com.tduck.cloud.ai.vo.AiChatResponse;
import com.tduck.cloud.common.util.JsonUtils;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * DeepSeek Provider 实现
 */
@Slf4j
public class DeepSeekProvider implements AiProvider {

    private final AiProviderConfig config;
    @Getter
    private final AIService aiServiceText;
    @Getter
    private final AIService aiServiceJson;

    public DeepSeekProvider(AiProviderConfig config) {
        this.config = config;
        this.aiServiceText = buildAIService(false);
        this.aiServiceJson = buildAIService(true);
    }

    private AIService buildAIService(boolean json) {
        AIConfigBuilder builder = new AIConfigBuilder(ModelName.DEEPSEEK.getValue())
                .setApiKey(config.getApiKey())
                .setApiUrl(config.getBaseUrl())
                .setModel(StrUtil.emptyToDefault(config.getModelName(), Models.DeepSeek.DEEPSEEK_CHAT.getModel()));

        if (json) {
            boolean isDeepSeekOfficial = StrUtil.isNotBlank(config.getBaseUrl())
                    && StrUtil.containsIgnoreCase(config.getBaseUrl(), "api.deepseek.com");
            if (isDeepSeekOfficial) {
                builder.putAdditionalConfig("response_format", MapUtil.of("type", "json_object"));
            }
        }

        AIConfig aiConfig = builder.build();
        return AIServiceFactory.getAIService(aiConfig);
    }

    @Override
    public AiChatResult chat(List<Message> messages, boolean json) {
        AIService aiService = json ? aiServiceJson : aiServiceText;
        String res = aiService.chat(messages);
        if (StrUtil.isBlank(res)) {
            return new AiChatResult();
        }
        return JsonUtils.jsonToObj(res, AiChatResult.class);
    }

    @Override
    public Flux<AiChatResponse> chatFlux(List<Message> messages, boolean json) {
        AIService aiService = json ? aiServiceJson : aiServiceText;
        return Flux.create(sink -> {
            try {
                aiService.chat(messages, chunk -> {
                    if ("data: [DONE]".equals(chunk)) {
                        sink.complete();
                    } else {
                        AiChatResponse response = AiChatResponse.build(chunk);
                        sink.next(response);
                    }
                });
            } catch (Exception e) {
                log.error("DeepSeek chatFlux error", e);
                sink.error(e);
            }
        });
    }

    @Override
    public boolean testConnection() {
        try {
            List<Message> messages = new cn.hutool.core.collection.CollUtil.ArrayList<>();
            messages.add(new Message("user", "Hello"));
            AiChatResult result = chat(messages, false);
            return result != null && result.getChoices() != null && !result.getChoices().isEmpty();
        } catch (Exception e) {
            log.error("DeepSeek testConnection failed", e);
            return false;
        }
    }
}
