package com.tduck.cloud.ai.provider;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * AI Provider 类型枚举
 */
@Getter
@AllArgsConstructor
public enum AiProviderEnum {
    DEEPSEEK("deepseek", "DeepSeek"),
    OPENAI("openai", "OpenAI"),
    CUSTOM("custom", "自定义");

    private final String code;
    private final String name;

    public static AiProviderEnum fromCode(String code) {
        for (AiProviderEnum e : values()) {
            if (e.code.equalsIgnoreCase(code)) {
                return e;
            }
        }
        return DEEPSEEK;
    }
}
