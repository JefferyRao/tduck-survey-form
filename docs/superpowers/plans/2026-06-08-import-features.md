# ImportFormItem 增强功能实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 为问卷编辑器的"导入题目"功能增加文档上传解析和 AI 优化问卷两个特性。

**Architecture:** 后端新增 AI Provider 抽象层（接口+工厂+DeepSeek/OpenAI 实现）和文档解析服务（PDFBox/POI/commonmark），通过 REST API 暴露。前端创建新的 ImportFormItem 组件，集成文件上传和 AI 优化按钮到导入题目对话框。

**Tech Stack:** Java 8, Spring Boot 2.7, MyBatis-Plus, Hutool AI, Apache PDFBox, Apache POI, commonmark-java, Vue 2, Element UI 2.15

---

## 文件结构

### 后端新增文件 (tduck-survey-form)

| 文件 | 职责 |
|------|------|
| `tduck-ai/src/main/java/com/tduck/cloud/ai/provider/AiProvider.java` | AI Provider 接口 |
| `tduck-ai/src/main/java/com/tduck/cloud/ai/provider/AiProviderConfig.java` | Provider 配置 VO |
| `tduck-ai/src/main/java/com/tduck/cloud/ai/provider/AiProviderFactory.java` | Provider 工厂 |
| `tduck-ai/src/main/java/com/tduck/cloud/ai/provider/AiProviderEnum.java` | Provider 类型枚举 |
| `tduck-ai/src/main/java/com/tduck/cloud/ai/provider/DeepSeekProvider.java` | DeepSeek 实现 |
| `tduck-ai/src/main/java/com/tduck/cloud/ai/provider/OpenAiProvider.java` | OpenAI 兼容实现 |
| `tduck-ai/src/main/java/com/tduck/cloud/ai/controller/AiSettingsController.java` | AI 设置接口 |
| `tduck-ai/src/main/resources/form-optimize-prompt.md` | AI 优化 prompt |
| `tduck-form/src/main/java/com/tduck/cloud/form/service/DocumentParseService.java` | 文档解析接口 |
| `tduck-form/src/main/java/com/tduck/cloud/form/service/impl/DocumentParseServiceImpl.java` | 文档解析实现 |
| `tduck-api/src/main/java/com/tduck/cloud/api/web/controller/UserFormImportController.java` | 导入接口 |
| `tduck-api/src/main/java/com/tduck/cloud/api/web/request/AiOptimizeRequest.java` | AI 优化请求 DTO |

### 后端修改文件

| 文件 | 修改内容 |
|------|---------|
| `tduck-form/pom.xml` | 添加 PDFBox、commonmark 依赖 |
| `tduck-common/src/main/java/com/tduck/cloud/envconfig/constant/ConfigConstants.java` | 添加 `AI_PROVIDER_CONFIG` 常量 |
| `tduck-ai/src/main/java/com/tduck/cloud/ai/config/AiConfiguration.java` | 改用 Factory 获取 Provider |
| `tduck-ai/src/main/java/com/tduck/cloud/ai/util/AiChatUtils.java` | 改用 Factory 获取 AIService |

### 前端新增文件 (tduck-front)

| 文件 | 职责 |
|------|------|
| `src/api/project/import.js` | 导入相关 API |
| `src/views/form/editor/ImportFormItem.vue` | 新的导入题目组件 |

### 前端修改文件

| 文件 | 修改内容 |
|------|---------|
| `src/views/form/editor/index.vue` | 集成新 ImportFormItem |
| `src/views/manage/system/subconfig/DeepSeekConfig.vue` | 改为通用 AI Provider 配置 |
| `src/views/manage/system/index.vue` | 更新 AI 配置标签名 |

---

## Task 1: 添加 Maven 依赖

**Files:**
- Modify: `tduck-form/pom.xml`

- [ ] **Step 1: 在 tduck-form/pom.xml 中添加 PDFBox 和 commonmark 依赖**

```xml
<!-- 在 <dependencies> 标签内添加 -->
<dependency>
    <groupId>org.apache.pdfbox</groupId>
    <artifactId>pdfbox</artifactId>
    <version>2.0.29</version>
</dependency>
<dependency>
    <groupId>org.commonmark</groupId>
    <artifactId>commonmark</artifactId>
    <version>0.22.0</version>
</dependency>
```

- [ ] **Step 2: 验证依赖下载**

Run: `cd D:/01-project/tduck/tduck-survey-form && mvn dependency:resolve -pl tduck-form -q`
Expected: 无报错，依赖下载成功

- [ ] **Step 3: Commit**

```bash
cd D:/01-project/tduck/tduck-survey-form
git add tduck-form/pom.xml
git commit -m "deps: add PDFBox and commonmark for document parsing"
```

---

## Task 2: 创建 AI Provider 接口和枚举

**Files:**
- Create: `tduck-ai/src/main/java/com/tduck/cloud/ai/provider/AiProvider.java`
- Create: `tduck-ai/src/main/java/com/tduck/cloud/ai/provider/AiProviderConfig.java`
- Create: `tduck-ai/src/main/java/com/tduck/cloud/ai/provider/AiProviderEnum.java`

- [ ] **Step 1: 创建 AiProvider 接口**

```java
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
```

- [ ] **Step 2: 创建 AiProviderConfig VO**

```java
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
```

- [ ] **Step 3: 创建 AiProviderEnum 枚举**

```java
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
```

- [ ] **Step 4: Commit**

```bash
cd D:/01-project/tduck/tduck-survey-form
git add tduck-ai/src/main/java/com/tduck/cloud/ai/provider/
git commit -m "feat: add AI Provider interface, config VO, and enum"
```

---

## Task 3: 创建 DeepSeek 和 OpenAI Provider 实现

**Files:**
- Create: `tduck-ai/src/main/java/com/tduck/cloud/ai/provider/DeepSeekProvider.java`
- Create: `tduck-ai/src/main/java/com/tduck/cloud/ai/provider/OpenAiProvider.java`

- [ ] **Step 1: 创建 DeepSeekProvider**

```java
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
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * DeepSeek Provider 实现
 */
@Slf4j
public class DeepSeekProvider implements AiProvider {

    private final AiProviderConfig config;
    private final AIService aiServiceText;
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
```

- [ ] **Step 2: 创建 OpenAiProvider**

```java
package com.tduck.cloud.ai.provider;

import cn.hutool.ai.AIServiceFactory;
import cn.hutool.ai.ModelName;
import cn.hutool.ai.core.AIConfig;
import cn.hutool.ai.core.AIConfigBuilder;
import cn.hutool.ai.core.AIService;
import cn.hutool.ai.core.Message;
import cn.hutool.core.util.StrUtil;
import com.tduck.cloud.ai.vo.AiChatResult;
import com.tduck.cloud.ai.vo.AiChatResponse;
import com.tduck.cloud.common.util.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * OpenAI 兼容 Provider 实现
 */
@Slf4j
public class OpenAiProvider implements AiProvider {

    private final AiProviderConfig config;
    private final AIService aiServiceText;
    private final AIService aiServiceJson;

    public OpenAiProvider(AiProviderConfig config) {
        this.config = config;
        this.aiServiceText = buildAIService(false);
        this.aiServiceJson = buildAIService(true);
    }

    private AIService buildAIService(boolean json) {
        AIConfigBuilder builder = new AIConfigBuilder(ModelName.OPENAI.getValue())
                .setApiKey(config.getApiKey())
                .setApiUrl(config.getBaseUrl())
                .setModel(StrUtil.emptyToDefault(config.getModelName(), "gpt-4o"));

        if (json) {
            builder.putAdditionalConfig("response_format", java.util.Collections.singletonMap("type", "json_object"));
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
                log.error("OpenAI chatFlux error", e);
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
            log.error("OpenAI testConnection failed", e);
            return false;
        }
    }
}
```

- [ ] **Step 3: Commit**

```bash
cd D:/01-project/tduck/tduck-survey-form
git add tduck-ai/src/main/java/com/tduck/cloud/ai/provider/DeepSeekProvider.java
git add tduck-ai/src/main/java/com/tduck/cloud/ai/provider/OpenAiProvider.java
git commit -m "feat: add DeepSeek and OpenAI provider implementations"
```

---

## Task 4: 创建 AiProviderFactory 并修改 ConfigConstants

**Files:**
- Create: `tduck-ai/src/main/java/com/tduck/cloud/ai/provider/AiProviderFactory.java`
- Modify: `tduck-common/src/main/java/com/tduck/cloud/envconfig/constant/ConfigConstants.java`
- Modify: `tduck-ai/src/main/java/com/tduck/cloud/ai/config/AiConfiguration.java`
- Modify: `tduck-ai/src/main/java/com/tduck/cloud/ai/util/AiChatUtils.java`

- [ ] **Step 1: 在 ConfigConstants 中添加新常量**

在 `ConfigConstants.java` 接口中添加：
```java
String AI_PROVIDER_CONFIG = "aiProviderConfig";
```

- [ ] **Step 2: 创建 AiProviderFactory**

```java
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
```

- [ ] **Step 3: 修改 AiConfiguration 改用 Factory**

将 `AiConfiguration.java` 改为：

```java
package com.tduck.cloud.ai.config;

import cn.hutool.ai.core.AIService;
import com.tduck.cloud.ai.provider.AiProviderFactory;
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
        // 通过 Factory 获取 Provider，再从中获取 AIService
        // 保持向后兼容：旧代码通过 AiConfiguration.getAiServiceJson() 获取
        try {
            com.tduck.cloud.ai.provider.AiProvider provider = AiProviderFactory.getProvider();
            if (provider != null) {
                // 通过反射或直接调用获取内部 AIService
                // 简单方案：让 Provider 暴露 AIService getter
                if (provider instanceof com.tduck.cloud.ai.provider.DeepSeekProvider) {
                    aiServiceJson = ((com.tduck.cloud.ai.provider.DeepSeekProvider) provider).getAiServiceJson();
                    aiServiceText = ((com.tduck.cloud.ai.provider.DeepSeekProvider) provider).getAiServiceText();
                } else if (provider instanceof com.tduck.cloud.ai.provider.OpenAiProvider) {
                    aiServiceJson = ((com.tduck.cloud.ai.provider.OpenAiProvider) provider).getAiServiceJson();
                    aiServiceText = ((com.tduck.cloud.ai.provider.OpenAiProvider) provider).getAiServiceText();
                }
            }
        } catch (Exception e) {
            // 配置未就绪时静默失败
        }
    }
}
```

同时在 `DeepSeekProvider` 和 `OpenAiProvider` 中添加 getter：

```java
// DeepSeekProvider 中添加
@Getter
private final AIService aiServiceJson;
@Getter
private final AIService aiServiceText;

// 构造函数中改为
this.aiServiceText = buildAIService(false);
this.aiServiceJson = buildAIService(true);
```

```java
// OpenAiProvider 中添加同样的 getter
```

- [ ] **Step 4: 修改 AiChatUtils 使用 Factory**

将 `AiChatUtils.java` 中获取 AIService 的方式改为：

```java
// 在 createChatFlux 方法中，将
AIService aiService = json ? AiConfiguration.getAiServiceJson() : AiConfiguration.getAiServiceText();
// 改为
AiProvider provider = AiProviderFactory.getProvider();
if (provider == null) {
    sink.error(new RuntimeException("AI 服务未配置"));
    return;
}
// 使用 provider.chatFlux 直接调用
```

实际上更简单的方案是保持 `AiChatUtils` 不变，因为它通过 `AiConfiguration` 获取 AIService，而 `AiConfiguration` 已经委托给了 Factory。

- [ ] **Step 5: 验证编译**

Run: `cd D:/01-project/tduck/tduck-survey-form && mvn compile -pl tduck-ai -am -q`
Expected: 编译成功

- [ ] **Step 6: Commit**

```bash
cd D:/01-project/tduck/tduck-survey-form
git add tduck-ai/src/main/java/com/tduck/cloud/ai/provider/AiProviderFactory.java
git add tduck-common/src/main/java/com/tduck/cloud/envconfig/constant/ConfigConstants.java
git add tduck-ai/src/main/java/com/tduck/cloud/ai/config/AiConfiguration.java
git add tduck-ai/src/main/java/com/tduck/cloud/ai/util/AiChatUtils.java
git commit -m "feat: add AiProviderFactory and refactor AiConfiguration to use it"
```

---

## Task 5: 创建文档解析服务

**Files:**
- Create: `tduck-form/src/main/java/com/tduck/cloud/form/service/DocumentParseService.java`
- Create: `tduck-form/src/main/java/com/tduck/cloud/form/service/impl/DocumentParseServiceImpl.java`

- [ ] **Step 1: 创建 DocumentParseService 接口**

```java
package com.tduck.cloud.form.service;

import org.springframework.web.multipart.MultipartFile;

/**
 * 文档解析服务
 */
public interface DocumentParseService {

    /**
     * 解析文档为纯文本
     *
     * @param file 上传的文件
     * @return 解析后的纯文本内容
     */
    String parseDocument(MultipartFile file);
}
```

- [ ] **Step 2: 创建 DocumentParseServiceImpl 实现**

```java
package com.tduck.cloud.form.service.impl;

import cn.hutool.core.util.StrUtil;
import com.tduck.cloud.form.service.DocumentParseService;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.text.TextContentRenderer;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 文档解析服务实现
 */
@Slf4j
@Service
public class DocumentParseServiceImpl implements DocumentParseService {

    private static final List<String> ALLOWED_EXTENSIONS = Arrays.asList(
            ".pdf", ".doc", ".docx", ".md", ".txt"
    );

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10MB

    @Override
    public String parseDocument(MultipartFile file) {
        validateFile(file);

        String filename = file.getOriginalFilename();
        if (filename == null) {
            throw new RuntimeException("文件名为空");
        }

        String ext = getExtension(filename).toLowerCase();
        try {
            switch (ext) {
                case ".pdf":
                    return parsePdf(file);
                case ".docx":
                    return parseDocx(file);
                case ".doc":
                    throw new RuntimeException("暂不支持 .doc 格式，请转换为 .docx 后重新上传");
                case ".md":
                    return parseMarkdown(file);
                case ".txt":
                    return parseTxt(file);
                default:
                    throw new RuntimeException("不支持的文件格式: " + ext);
            }
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            log.error("文档解析失败: {}", filename, e);
            throw new RuntimeException("文档解析失败: " + e.getMessage());
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new RuntimeException("上传文件为空");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new RuntimeException("文件大小不能超过 10MB");
        }
        String filename = file.getOriginalFilename();
        if (filename == null) {
            throw new RuntimeException("文件名为空");
        }
        String ext = getExtension(filename).toLowerCase();
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new RuntimeException("仅支持 PDF/Word/Markdown/文本文件");
        }
    }

    private String parsePdf(MultipartFile file) throws IOException {
        try (PDDocument document = PDDocument.load(file.getInputStream())) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);
            if (StrUtil.isBlank(text)) {
                throw new RuntimeException("PDF 文件无法解析，请检查是否加密");
            }
            return text.trim();
        }
    }

    private String parseDocx(MultipartFile file) throws IOException {
        try (XWPFDocument doc = new XWPFDocument(file.getInputStream())) {
            StringBuilder sb = new StringBuilder();
            for (XWPFParagraph paragraph : doc.getParagraphs()) {
                String text = paragraph.getText();
                if (StrUtil.isNotBlank(text)) {
                    sb.append(text).append("\n");
                }
            }
            String result = sb.toString().trim();
            if (StrUtil.isBlank(result)) {
                throw new RuntimeException("Word 文件内容为空");
            }
            return result;
        }
    }

    private String parseMarkdown(MultipartFile file) throws IOException {
        String content = new String(file.getBytes(), StandardCharsets.UTF_8);
        Parser parser = Parser.builder().build();
        org.commonmark.node.Node document = parser.parse(content);
        TextContentRenderer renderer = TextContentRenderer.builder().build();
        String text = renderer.render(document);
        if (StrUtil.isBlank(text)) {
            throw new RuntimeException("Markdown 文件内容为空");
        }
        return text.trim();
    }

    private String parseTxt(MultipartFile file) throws IOException {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String text = reader.lines().collect(Collectors.joining("\n"));
            if (StrUtil.isBlank(text)) {
                throw new RuntimeException("文本文件内容为空");
            }
            return text.trim();
        }
    }

    private String getExtension(String filename) {
        int lastDot = filename.lastIndexOf('.');
        if (lastDot < 0) {
            return "";
        }
        return filename.substring(lastDot);
    }
}
```

- [ ] **Step 3: 验证编译**

Run: `cd D:/01-project/tduck/tduck-survey-form && mvn compile -pl tduck-form -am -q`
Expected: 编译成功

- [ ] **Step 4: Commit**

```bash
cd D:/01-project/tduck/tduck-survey-form
git add tduck-form/src/main/java/com/tduck/cloud/form/service/DocumentParseService.java
git add tduck-form/src/main/java/com/tduck/cloud/form/service/impl/DocumentParseServiceImpl.java
git commit -m "feat: add DocumentParseService for PDF/Word/Markdown/TXT parsing"
```

---

## Task 6: 创建 AI 优化 Prompt

**Files:**
- Create: `tduck-ai/src/main/resources/form-optimize-prompt.md`

- [ ] **Step 1: 创建 prompt 文件**

```markdown
你是一个问卷设计和格式转换专家。请完成以下两个任务：

## 任务一：格式转换
将用户输入的问卷内容转换为标准格式：
- 每道题格式：类型。题目标题
- 选项换行排列
- 支持的类型：单行文本、多行文本、数字、单选、多选、下拉、日期、文字描述
- 必填题目标注：在题目后加 [必填]

## 任务二：科学性优化
1. 题目措辞：清晰、无歧义、避免引导性
2. 选项设计：互斥、穷尽、平衡
3. 逻辑顺序：从易到难、从一般到具体
4. 题目数量：精简冗余、保留核心
5. 量表选择：合适的量表类型

## 输出要求
- 直接输出优化后的问卷文本
- 保持标准格式（类型。题目标题 + 换行选项）
- 不要输出解释说明
```

- [ ] **Step 2: Commit**

```bash
cd D:/01-project/tduck/tduck-survey-form
git add tduck-ai/src/main/resources/form-optimize-prompt.md
git commit -m "feat: add AI optimize prompt for questionnaire optimization"
```

---

## Task 7: 创建 AI 设置接口

**Files:**
- Create: `tduck-ai/src/main/java/com/tduck/cloud/ai/controller/AiSettingsController.java`

- [ ] **Step 1: 创建 AiSettingsController**

```java
package com.tduck.cloud.ai.controller;

import com.tduck.cloud.ai.provider.AiProviderConfig;
import com.tduck.cloud.ai.provider.AiProviderFactory;
import com.tduck.cloud.common.util.JsonUtils;
import com.tduck.cloud.common.util.Result;
import com.tduck.cloud.common.util.SpringContextUtils;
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
        entity.setEnvValue(JsonUtils.objToJson(config));
        sysEnvConfigService.saveConfig(entity);
        // 刷新 Provider
        AiProviderFactory.refresh();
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
```

- [ ] **Step 2: 验证编译**

Run: `cd D:/01-project/tduck/tduck-survey-form && mvn compile -pl tduck-ai -am -q`
Expected: 编译成功

- [ ] **Step 3: Commit**

```bash
cd D:/01-project/tduck/tduck-survey-form
git add tduck-ai/src/main/java/com/tduck/cloud/ai/controller/AiSettingsController.java
git commit -m "feat: add AiSettingsController for AI provider config CRUD"
```

---

## Task 8: 创建导入接口 (UserFormImportController)

**Files:**
- Create: `tduck-api/src/main/java/com/tduck/cloud/api/web/controller/UserFormImportController.java`
- Create: `tduck-api/src/main/java/com/tduck/cloud/api/web/request/AiOptimizeRequest.java`

- [ ] **Step 1: 创建 AiOptimizeRequest DTO**

```java
package com.tduck.cloud.api.web.request;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * AI 优化请求
 */
@Data
public class AiOptimizeRequest {

    @NotBlank(message = "内容不能为空")
    private String content;

    /**
     * 表单 key（可选）
     */
    private String formKey;
}
```

- [ ] **Step 2: 创建 UserFormImportController**

```java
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
```

- [ ] **Step 3: 验证编译**

Run: `cd D:/01-project/tduck/tduck-survey-form && mvn compile -pl tduck-api -am -q`
Expected: 编译成功

- [ ] **Step 4: Commit**

```bash
cd D:/01-project/tduck/tduck-survey-form
git add tduck-api/src/main/java/com/tduck/cloud/api/web/controller/UserFormImportController.java
git add tduck-api/src/main/java/com/tduck/cloud/api/web/request/AiOptimizeRequest.java
git commit -m "feat: add UserFormImportController with parse-doc and ai-optimize endpoints"
```

---

## Task 9: 创建前端 API 服务

**Files:**
- Create: `D:\01-project\tduck\tduck-front\src\api\project\import.js`

- [ ] **Step 1: 创建 import.js API 文件**

```javascript
import request from '@/api/index'
import { postRequest } from '../baseRequest'

// 上传文档解析
export function parseDocument(file) {
  const formData = new FormData()
  formData.append('file', file)
  return request({
    url: '/user/form/import/parse-doc',
    method: 'post',
    data: formData,
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  })
}

// AI 优化问卷内容
export function aiOptimizeRequest(data) {
  return postRequest('/user/form/import/ai-optimize', data)
}

// 获取 AI 配置
export function getAiConfig() {
  return request({
    url: '/sys/config/ai',
    method: 'get'
  })
}

// 保存 AI 配置
export function saveAiConfig(data) {
  return request({
    url: '/sys/config/ai',
    method: 'post',
    data: data
  })
}

// 测试 AI 连接
export function testAiConnection(data) {
  return request({
    url: '/sys/config/ai/test',
    method: 'post',
    data: data
  })
}
```

- [ ] **Step 2: Commit**

```bash
cd D:/01-project/tduck/tduck-front
git add src/api/project/import.js
git commit -m "feat: add import API service for document parse and AI optimize"
```

---

## Task 10: 创建 ImportFormItem 组件

**Files:**
- Create: `D:\01-project\tduck\tduck-front\src\views\form\editor\ImportFormItem.vue`

- [ ] **Step 1: 创建 ImportFormItem.vue 组件**

```vue
<template>
  <el-dialog
    title="导入题目"
    :visible.sync="dialogVisible"
    :close-on-click-modal="false"
    append-to-body
    width="70%"
    :class="fullscreen ? 't-dialog--fullscreen' : 't-dialog'"
    :fullscreen="fullscreen"
  >
    <div slot="title" class="t__dialog__header">
      <span class="el-dialog__title">导入题目</span>
      <div class="t__dialog__menu">
        <i
          :class="fullscreen ? 'el-icon-news' : 'el-icon-full-screen'"
          class="el-dialog__close"
          @click="fullscreen = !fullscreen"
        />
      </div>
    </div>

    <el-tabs v-model="activeName">
      <el-tab-pane label="文本导入" name="textImport">
        <div class="import-toolbar">
          <el-upload
            :action="uploadUrl"
            :headers="uploadHeaders"
            :show-file-list="false"
            :before-upload="beforeUpload"
            :on-success="onUploadSuccess"
            :on-error="onUploadError"
            accept=".pdf,.docx,.md,.txt"
          >
            <el-button size="small" icon="el-icon-upload2" :loading="uploading">
              {{ uploading ? '解析中...' : '上传文档' }}
            </el-button>
          </el-upload>
          <el-button
            size="small"
            icon="el-icon-magic-stick"
            :loading="optimizing"
            :disabled="!content.trim()"
            @click="handleAiOptimize"
          >
            {{ optimizing ? '优化中...' : 'AI 优化' }}
          </el-button>
          <el-button size="small" icon="el-icon-delete" @click="content = ''">
            清空
          </el-button>
          <div v-if="statusText" class="import-status">
            <i :class="statusIcon" /> {{ statusText }}
          </div>
        </div>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-input
              v-model="content"
              type="textarea"
              :autosize="{ minRows: 20, maxRows: 20 }"
              placeholder="请将准备好的内容按格式粘贴到这里，或上传文档自动解析"
              @change="handleSplitContent"
            />
          </el-col>
          <el-col :span="12">
            <el-scrollbar class="preview-scrollbar">
              <generate-form
                v-if="formConf.fields.length"
                :key="formParseKey"
                ref="generateForm"
                :form-conf="formConf"
                style="margin-bottom: 40px"
              />
              <div v-else class="preview-empty">
                <i class="el-icon-document" />
                <p>预览区域</p>
                <p class="preview-hint">在左侧输入内容后，这里会显示解析预览</p>
              </div>
            </el-scrollbar>
          </el-col>
        </el-row>
      </el-tab-pane>
      <el-tab-pane label="导入帮助" name="importHelp">
        <div class="help-content">
          <h4>支持的格式</h4>
          <p>每道题使用以下格式：</p>
          <pre>类型。题目标题
选项1
选项2
选项3</pre>
          <h4>支持的题型</h4>
          <ul>
            <li><b>单行文本</b> - 短文本输入</li>
            <li><b>多行文本</b> - 长文本输入</li>
            <li><b>数字</b> - 数字输入</li>
            <li><b>单选</b> - 单选题（需提供选项）</li>
            <li><b>多选</b> - 多选题（需提供选项）</li>
            <li><b>下拉</b> - 下拉选择（需提供选项）</li>
            <li><b>日期</b> - 日期选择</li>
            <li><b>文字描述</b> - 纯文字说明</li>
          </ul>
          <h4>示例</h4>
          <pre>单行文本。您的姓名
单选。您的性别
男
女
多选。您的兴趣爱好
阅读
运动
音乐
旅行
数字。您的年龄
日期。您的出生日期</pre>
          <h4>文档上传</h4>
          <p>支持上传 PDF、Word (.docx)、Markdown (.md)、纯文本 (.txt) 文件，系统会自动解析文档内容。</p>
          <h4>AI 优化</h4>
          <p>点击"AI 优化"按钮，AI 会自动优化问卷的格式和科学性，包括题目措辞、选项设计、逻辑顺序等。</p>
        </div>
      </el-tab-pane>
    </el-tabs>

    <div slot="footer">
      <el-button @click="dialogVisible = false">取 消</el-button>
      <el-button type="primary" @click="handleImport">确 定</el-button>
    </div>
  </el-dialog>
</template>

<script>
import { getToken } from '@/utils/auth'
import { parseDocument, aiOptimizeRequest } from '@/api/project/import'
import { batchCreateProjectItem } from '@/api/project/form'
import GenerateForm from 'tduck-form-generator/GenerateForm'

export default {
  name: 'ImportFormItem',
  components: { GenerateForm },
  props: {
    formKey: {
      type: String,
      default: ''
    }
  },
  data() {
    return {
      activeName: 'textImport',
      content: '',
      dialogVisible: false,
      fullscreen: false,
      formConf: { fields: [], labelPosition: 'top', formKey: 'temp001' },
      formParseKey: '',
      uploading: false,
      optimizing: false,
      statusText: '',
      statusIcon: ''
    }
  },
  computed: {
    uploadUrl() {
      return process.env.VUE_APP_API_ROOT + '/user/form/import/parse-doc'
    },
    uploadHeaders() {
      return { token: getToken() }
    },
    allComponentList() {
      // 从 tduck-form-generator 获取组件列表
      try {
        const TduckForm = require('tduck-form-generator')
        const components = TduckForm.components || {}
        const list = []
        Object.values(components).forEach(comp => {
          if (comp && comp.config) {
            list.push(comp)
          }
        })
        return list
      } catch (e) {
        return []
      }
    }
  },
  methods: {
    showDialog() {
      this.dialogVisible = true
    },

    handleSplitContent() {
      // 解析文本内容为表单项
      const lines = this.content.split('\n').filter(l => l.trim())
      const fields = []
      let currentField = null

      for (const line of lines) {
        const match = line.match(/^(单行文本|多行文本|数字|单选|多选|下拉|日期|文字描述)[。.](.+)/)
        if (match) {
          if (currentField) {
            fields.push(currentField)
          }
          const typeMap = {
            '单行文本': 'INPUT',
            '多行文本': 'TEXTAREA',
            '数字': 'NUMBER',
            '单选': 'RADIO',
            '多选': 'CHECKBOX',
            '下拉': 'SELECT',
            '日期': 'DATE',
            '文字描述': 'DESC_TEXT'
          }
          currentField = {
            type: typeMap[match[1]] || 'INPUT',
            label: match[2].replace(/\[必填\]/, '').trim(),
            required: match[2].includes('[必填]'),
            options: []
          }
        } else if (currentField && currentField.options) {
          currentField.options.push({ label: line.trim(), value: line.trim() })
        }
      }
      if (currentField) {
        fields.push(currentField)
      }

      // 转换为 formConf 格式
      this.formConf.fields = fields.map((f, i) => ({
        typeId: f.type,
        config: {
          formId: f.type.toLowerCase() + '-' + Date.now() + '-' + i,
          label: f.label,
          required: f.required,
          options: f.options.length > 0 ? f.options : undefined
        },
        vModel: f.type.toLowerCase() + '-' + Date.now() + '-' + i
      }))
      this.formParseKey = 'import-preview-' + Date.now()
    },

    beforeUpload(file) {
      const allowedTypes = ['application/pdf', 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
        'text/markdown', 'text/plain', 'application/octet-stream']
      const allowedExts = ['.pdf', '.docx', '.md', '.txt']
      const ext = file.name.substring(file.name.lastIndexOf('.')).toLowerCase()

      if (!allowedExts.includes(ext)) {
        this.$message.error('仅支持 PDF/Word/Markdown/文本文件')
        return false
      }
      if (file.size > 10 * 1024 * 1024) {
        this.$message.error('文件大小不能超过 10MB')
        return false
      }

      this.uploading = true
      this.statusText = '正在解析文档...'
      this.statusIcon = 'el-icon-loading'
      return true
    },

    onUploadSuccess(response) {
      this.uploading = false
      if (response.code === 200 && response.data) {
        this.content = response.data
        this.handleSplitContent()
        this.statusText = '文档解析完成'
        this.statusIcon = 'el-icon-success'
        this.$message.success('文档解析成功')
      } else {
        this.statusText = '解析失败: ' + (response.msg || '未知错误')
        this.statusIcon = 'el-icon-error'
        this.$message.error(response.msg || '文档解析失败')
      }
    },

    onUploadError() {
      this.uploading = false
      this.statusText = '上传失败'
      this.statusIcon = 'el-icon-error'
      this.$message.error('文档上传失败，请重试')
    },

    async handleAiOptimize() {
      if (!this.content.trim()) {
        this.$message.warning('请先输入或上传问卷内容')
        return
      }

      this.optimizing = true
      this.statusText = 'AI 正在优化问卷...'
      this.statusIcon = 'el-icon-loading'

      try {
        const res = await aiOptimizeRequest({
          content: this.content,
          formKey: this.formKey
        })
        if (res.code === 200 && res.data) {
          this.content = res.data
          this.handleSplitContent()
          this.statusText = 'AI 优化完成'
          this.statusIcon = 'el-icon-success'
          this.$message.success('问卷优化完成')
        } else {
          this.statusText = '优化失败: ' + (res.msg || '未知错误')
          this.statusIcon = 'el-icon-error'
          this.$message.error(res.msg || 'AI 优化失败')
        }
      } catch (e) {
        this.statusText = '优化失败'
        this.statusIcon = 'el-icon-error'
        this.$message.error('AI 服务响应异常，请稍后重试')
      } finally {
        this.optimizing = false
      }
    },

    async handleImport() {
      if (!this.formConf.fields.length) {
        this.$message.warning('请先输入或上传问卷内容')
        return
      }

      const items = this.formConf.fields.map(f => ({
        type: f.typeId,
        formItemId: f.config.formId,
        label: f.config.label,
        required: f.config.required,
        formKey: this.formKey,
        scheme: f
      }))

      try {
        await batchCreateProjectItem(items)
        this.$message.success('导入成功')
        this.$emit('success')
        this.dialogVisible = false
      } catch (e) {
        this.$message.error('导入失败，请重试')
      }
    }
  }
}
</script>

<style lang="scss" scoped>
.import-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
  padding: 8px 0;
  border-bottom: 1px solid #f0f0f0;
}

.import-status {
  margin-left: auto;
  font-size: 13px;
  color: #909399;
}

.preview-scrollbar {
  height: 500px;
  border: 1px solid #ebeef5;
  border-radius: 4px;
  padding: 12px;
}

.preview-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 400px;
  color: #c0c4cc;

  i {
    font-size: 48px;
    margin-bottom: 12px;
  }

  p {
    margin: 4px 0;
  }

  .preview-hint {
    font-size: 12px;
  }
}

.help-content {
  padding: 16px;
  max-height: 500px;
  overflow-y: auto;

  h4 {
    margin: 16px 0 8px;
    color: #303133;
  }

  pre {
    background: #f5f7fa;
    padding: 12px;
    border-radius: 4px;
    font-size: 13px;
    line-height: 1.6;
  }

  ul {
    padding-left: 20px;

    li {
      margin: 4px 0;
    }
  }
}

.t__dialog__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.t__dialog__menu {
  i {
    cursor: pointer;
    font-size: 16px;
    color: #909399;

    &:hover {
      color: #409eff;
    }
  }
}
</style>
```

- [ ] **Step 2: Commit**

```bash
cd D:/01-project/tduck/tduck-front
git add src/views/form/editor/ImportFormItem.vue
git commit -m "feat: add ImportFormItem component with file upload and AI optimize"
```

---

## Task 11: 集成 ImportFormItem 到编辑器

**Files:**
- Modify: `D:\01-project\tduck\tduck-front\src\views\form\editor\index.vue`

- [ ] **Step 1: 修改编辑器页面集成新组件**

```vue
<template>
  <div class="form-editor-wrapper">
    <FormDesign :question-mode="true" ref="formDesign" />
    <ImportFormItem
      ref="importItems"
      :form-key="formKey"
      @success="handleImportSuccess"
    />
  </div>
</template>

<script>
import TduckForm, { FormDesign } from 'tduck-form-generator'
import 'tduck-form-generator/dist/TduckForm.css'
import mixin from '../TduckFormMixin.js'
import ImportFormItem from './ImportFormItem.vue'

export default {
  name: 'FormEditor',
  components: {
    FormDesign,
    ImportFormItem
  },
  mixins: [mixin],
  data() {
    return {
      formKey: ''
    }
  },
  created() {
    this.formKey = this.$route.query.key || ''
  },
  mounted() {
    // 覆盖 FormDesign 的导入按钮行为
    this.$nextTick(() => {
      this.overrideImportButton()
    })
  },
  methods: {
    overrideImportButton() {
      // 查找导入按钮并绑定到新组件
      const importBtn = document.querySelector('.import-topic-box button')
      if (importBtn) {
        importBtn.addEventListener('click', (e) => {
          e.stopPropagation()
          this.$refs.importItems.showDialog()
        }, true)
      }
    },
    handleImportSuccess() {
      // 刷新表单列表
      if (this.$refs.formDesign && this.$refs.formDesign.queryProjectItems) {
        this.$refs.formDesign.queryProjectItems()
      }
    }
  }
}
</script>

<style lang="scss">
.form-editor-wrapper {
  height: 100%;
}
</style>
```

- [ ] **Step 2: Commit**

```bash
cd D:/01-project/tduck/tduck-front
git add src/views/form/editor/index.vue
git commit -m "feat: integrate ImportFormItem into form editor"
```

---

## Task 12: 更新 AI 设置页面

**Files:**
- Modify: `D:\01-project\tduck\tduck-front\src\views\manage\system\subconfig\DeepSeekConfig.vue`
- Modify: `D:\01-project\tduck\tduck-front\src\views\manage\system\index.vue`

- [ ] **Step 1: 更新 DeepSeekConfig.vue 为通用 AI Provider 配置**

```vue
<template>
  <div class="config-form-wrapper">
    <el-form ref="aiProviderConfig" :model="form" label-position="top" class="modern-form">
      <el-form-item label="启用 AI 服务" prop="enabled">
        <el-switch v-model="form.enabled" class="modern-switch" @change="handleEnabledChange" />
        <div class="form-hint">开启后，系统将启用 AI 大语言模型相关功能（问卷优化等）</div>
      </el-form-item>

      <template v-if="form.enabled">
        <el-form-item
          label="AI Provider"
          prop="providerType"
          :rules="form.enabled ? [{ required: true, message: '请选择 AI Provider', trigger: 'change' }] : []"
        >
          <el-select v-model="form.providerType" placeholder="请选择 AI Provider" class="modern-input" style="width: 100%">
            <el-option label="DeepSeek" value="deepseek" />
            <el-option label="OpenAI" value="openai" />
            <el-option label="自定义 (OpenAI 兼容)" value="custom" />
          </el-select>
          <div class="form-hint">选择 AI 服务提供商，或选择"自定义"接入 OpenAI 兼容的第三方服务</div>
        </el-form-item>

        <el-form-item
          label="API Key"
          prop="apiKey"
          :rules="form.enabled ? [{ required: true, message: '请输入 API Key', trigger: 'blur' }] : []"
        >
          <el-input v-model="form.apiKey" placeholder="例如：sk-..." show-password class="modern-input" />
          <div class="form-hint">从对应 AI 服务商开放平台获取的 API Key</div>
        </el-form-item>

        <el-form-item
          label="Base URL"
          prop="baseUrl"
          :rules="form.enabled ? [{ required: true, message: '请输入 Base URL', trigger: 'blur' }] : []"
        >
          <el-input v-model="form.baseUrl" :placeholder="baseUrlPlaceholder" class="modern-input" />
          <div class="form-hint">API 终结点地址</div>
        </el-form-item>

        <el-form-item
          label="模型名称"
          prop="modelName"
          :rules="form.enabled ? [{ required: true, message: '请输入模型名称', trigger: 'blur' }] : []"
        >
          <el-input v-model="form.modelName" :placeholder="modelNamePlaceholder" class="modern-input" />
          <div class="form-hint">大语言模型名称</div>
        </el-form-item>

        <el-form-item label="请求超时时间 (秒)" prop="timeout">
          <el-input-number v-model="form.timeout" :min="10" :max="300" class="modern-input" style="width: 100%" />
          <div class="form-hint">接口请求的超时限制，默认 60 秒，范围 10-300 秒</div>
        </el-form-item>
      </template>

      <el-form-item class="form-action">
        <el-button v-if="form.enabled" class="modern-btn" :loading="testing" @click="handleTest">
          测试连接
        </el-button>
        <el-button type="primary" class="modern-btn" @click="handleSubmit"> 保 存 配 置 </el-button>
      </el-form-item>
    </el-form>
  </div>
</template>

<script>
import { getAiConfig, saveAiConfig, testAiConnection } from '@/api/project/import'

export default {
  name: 'AiProviderConfig',
  data() {
    return {
      form: {
        enabled: false,
        providerType: 'deepseek',
        apiKey: '',
        baseUrl: 'https://api.deepseek.com/v1',
        modelName: 'deepseek-chat',
        timeout: 60
      },
      testing: false
    }
  },
  computed: {
    baseUrlPlaceholder() {
      const placeholders = {
        deepseek: 'https://api.deepseek.com/v1',
        openai: 'https://api.openai.com/v1',
        custom: '请输入自定义 API 地址'
      }
      return placeholders[this.form.providerType] || ''
    },
    modelNamePlaceholder() {
      const placeholders = {
        deepseek: 'deepseek-chat',
        openai: 'gpt-4o',
        custom: '请输入模型名称'
      }
      return placeholders[this.form.providerType] || ''
    }
  },
  watch: {
    'form.providerType'(val) {
      if (val === 'deepseek') {
        this.form.baseUrl = 'https://api.deepseek.com/v1'
        this.form.modelName = 'deepseek-chat'
      } else if (val === 'openai') {
        this.form.baseUrl = 'https://api.openai.com/v1'
        this.form.modelName = 'gpt-4o'
      }
    }
  },
  async created() {
    await this.loadConfig()
  },
  methods: {
    async loadConfig() {
      try {
        const res = await getAiConfig()
        if (res.code === 200 && res.data) {
          this.form = { ...this.form, ...res.data }
        }
      } catch (e) {
        console.error('加载 AI 配置失败', e)
      }
    },
    handleEnabledChange(val) {
      if (!val) {
        this.$refs.aiProviderConfig.clearValidate()
      }
    },
    async handleTest() {
      this.testing = true
      try {
        const res = await testAiConnection(this.form)
        if (res.code === 200) {
          this.$message.success('连接成功')
        } else {
          this.$message.error(res.msg || '连接失败')
        }
      } catch (e) {
        this.$message.error('连接测试失败')
      } finally {
        this.testing = false
      }
    },
    handleSubmit() {
      this.$refs.aiProviderConfig.validate((valid) => {
        if (valid) {
          saveAiConfig(this.form).then((res) => {
            if (res.code === 200) {
              this.msgSuccess('保存成功')
            }
          })
        }
      })
    }
  }
}
</script>

<style lang="scss" scoped>
.config-form-wrapper {
  max-width: 800px;
  margin-top: 32px;
  margin-left: 16px;
}

.modern-form {
  ::v-deep .el-form-item {
    margin-bottom: 28px;

    .el-form-item__label {
      font-weight: 600;
      color: #1e293b;
      padding-bottom: 8px;
      line-height: 1.4;
    }
  }

  .form-hint {
    font-size: 13px;
    color: #94a3b8;
    margin-top: 6px;
    line-height: 1.5;
  }

  .form-action {
    margin-top: 40px;
    padding-top: 24px;
    border-top: 1px solid #f1f5f9;
  }
}

.modern-input {
  ::v-deep .el-input__inner {
    border-radius: 8px;
    border: 1px solid #cbd5e1;
    padding: 0 16px;
    height: 42px;
    line-height: 42px;
    transition: all 0.2s ease;
    font-size: 14px;
    color: #334155;

    &:focus {
      border-color: #3b82f6;
      box-shadow: 0 0 0 3px rgba(59, 130, 246, 0.15);
    }

    &::placeholder {
      color: #94a3b8;
    }
  }

  ::v-deep .el-input-number__decrease,
  ::v-deep .el-input-number__increase {
    border-radius: 0 8px 8px 0;
    background-color: #f8fafc;
    border-left: 1px solid #cbd5e1;
    height: 40px;
    line-height: 40px;
  }

  ::v-deep .el-input-number__decrease {
    border-radius: 8px 0 0 8px;
    border-right: 1px solid #cbd5e1;
    border-left: none;
  }
}

.modern-btn {
  border-radius: 8px;
  font-weight: 500;
  padding: 12px 32px;
  font-size: 14px;
  transition: all 0.2s;
  border: none;

  &.el-button--primary {
    background: linear-gradient(135deg, #3b82f6 0%, #2563eb 100%);
    color: white;
    box-shadow: 0 4px 12px rgba(59, 130, 246, 0.3);

    &:hover {
      background: linear-gradient(135deg, #60a5fa 0%, #3b82f6 100%);
      transform: translateY(-1px);
      box-shadow: 0 6px 16px rgba(59, 130, 246, 0.4);
    }

    &:active {
      transform: translateY(1px);
    }
  }
}
</style>
```

- [ ] **Step 2: 更新 index.vue 中的标签名和组件引用**

在 `D:\01-project\tduck\tduck-front\src\views\manage\system\index.vue` 中：

将：
```html
<el-tab-pane label="AI 配置" name="deepSeekEnvConfig">
  <deep-seek-config v-if="activeName === 'deepSeekEnvConfig'" />
</el-tab-pane>
```

改为：
```html
<el-tab-pane label="AI 设置" name="deepSeekEnvConfig">
  <deep-seek-config v-if="activeName === 'deepSeekEnvConfig'" />
</el-tab-pane>
```

- [ ] **Step 3: Commit**

```bash
cd D:/01-project/tduck/tduck-front
git add src/views/manage/system/subconfig/DeepSeekConfig.vue
git add src/views/manage/system/index.vue
git commit -m "feat: update AI settings page to support multiple providers"
```

---

## Task 13: 验证和部署

- [ ] **Step 1: 后端完整编译**

Run: `cd D:/01-project/tduck/tduck-survey-form && mvn clean compile -DskipTests -q`
Expected: 编译成功，无错误

- [ ] **Step 2: 前端本地启动验证**

Run: `cd D:/01-project/tduck/tduck-front && npm run serve`
Expected: 启动成功，访问 http://localhost:8888

- [ ] **Step 3: 测试文档解析**

1. 登录系统
2. 进入表单编辑器
3. 点击"导入题目"
4. 上传一个 .txt 文件
5. 验证内容填入 textarea

- [ ] **Step 4: 测试 AI 优化**

1. 在"系统配置" → "AI 设置"中配置 API Key
2. 进入表单编辑器 → 导入题目
3. 粘贴一些问卷内容
4. 点击"AI 优化"
5. 验证优化后内容替换 textarea

- [ ] **Step 5: 部署后端**

```bash
cd D:/01-project/tduck/tduck-survey-form
./deploy.sh
```

- [ ] **Step 6: 部署前端**

```bash
cd D:/01-project/tduck/tduck-front
npm run build
# 将 dist/ 部署到 Nginx
```
