package com.tduck.cloud.api.web.controller;

import cn.hutool.ai.core.Message;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.tduck.cloud.ai.constant.MessageRoleConstants;
import com.tduck.cloud.ai.provider.AiProvider;
import com.tduck.cloud.ai.provider.AiProviderFactory;
import com.tduck.cloud.ai.util.AiChatUtils;
import com.tduck.cloud.ai.vo.AiChatResult;
import com.tduck.cloud.api.web.request.AiOptimizeRequest;
import com.tduck.cloud.common.util.Result;
import com.tduck.cloud.form.service.DocumentParseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.Valid;
import java.util.List;

/**
 * 表单导入接口
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/user/form/import")
public class UserFormImportController {

    private final DocumentParseService documentParseService;

    /**
     * 上传文档解析为纯文本
     */
    @PostMapping("/parse-doc")
    public Result<String> parseDocument(@RequestParam("file") MultipartFile file) {
        try {
            String text = documentParseService.parseDocument(file);
            return Result.success(text, "解析成功");
        } catch (RuntimeException e) {
            return Result.failed(e.getMessage());
        }
    }

    /**
     * AI 优化问卷内容
     */
    @PostMapping("/ai-optimize")
    public Result<String> aiOptimize(@Valid @RequestBody AiOptimizeRequest request) {
        // 检查 AI 是否配置
        AiProvider provider = AiProviderFactory.getProvider();
        if (provider == null) {
            return Result.failed("请先在系统配置中设置 AI 服务");
        }

        try {
            String promptContent = AiChatUtils.getPromptContent("form-optimize-prompt.md");
            List<Message> messages = CollUtil.newArrayList(
                    new Message(MessageRoleConstants.SYSTEM, promptContent),
                    new Message(MessageRoleConstants.USER, request.getContent())
            );

            AiChatResult chatResult = provider.chat(messages, false);
            if (chatResult == null || chatResult.getChoices() == null || chatResult.getChoices().isEmpty()) {
                return Result.failed("AI 返回内容为空，请重试");
            }

            String optimizedContent = chatResult.getFirstMessage().getContent();
            if (StrUtil.isBlank(optimizedContent)) {
                return Result.failed("AI 返回内容格式异常，请重试");
            }

            return Result.success(optimizedContent.trim(), "优化成功");
        } catch (Exception e) {
            log.error("AI 优化失败", e);
            return Result.failed("AI 服务响应异常: " + e.getMessage());
        }
    }
}
