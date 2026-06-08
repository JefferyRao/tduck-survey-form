package com.tduck.cloud.ai.provider;

import cn.hutool.ai.core.Message;
import com.tduck.cloud.ai.vo.AiChatResult;
import com.tduck.cloud.ai.vo.AiChatResponse;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * AI Provider 接口
 */
public interface AiProvider {

    /**
     * 同步聊天
     */
    AiChatResult chat(List<Message> messages, boolean json);

    /**
     * 流式聊天
     */
    Flux<AiChatResponse> chatFlux(List<Message> messages, boolean json);

    /**
     * 测试连接
     */
    boolean testConnection();
}
