package com.tduck.cloud.ai.config;

import cn.hutool.ai.core.AIService;
import com.tduck.cloud.ai.provider.AiProvider;
import com.tduck.cloud.ai.provider.AiProviderFactory;
import com.tduck.cloud.ai.provider.DeepSeekProvider;
import com.tduck.cloud.ai.provider.OpenAiProvider;
import lombok.Getter;

/**
 * api配置 - 委托给 AiProviderFactory
 */
public class AiConfiguration {

    @Getter
    private static AIService aiServiceJson;
    @Getter
    private static AIService aiServiceText;

    static {
        refresh();
    }

    /**
     * 刷新 AIService 实例（配置变更后调用）
     */
    public static synchronized void refresh() {
        try {
            AiProvider provider = AiProviderFactory.getProvider();
            if (provider != null) {
                if (provider instanceof DeepSeekProvider) {
                    aiServiceJson = ((DeepSeekProvider) provider).getAiServiceJson();
                    aiServiceText = ((DeepSeekProvider) provider).getAiServiceText();
                } else if (provider instanceof OpenAiProvider) {
                    aiServiceJson = ((OpenAiProvider) provider).getAiServiceJson();
                    aiServiceText = ((OpenAiProvider) provider).getAiServiceText();
                }
            }
        } catch (Exception e) {
            // 配置未就绪时静默失败
        }
    }
}
