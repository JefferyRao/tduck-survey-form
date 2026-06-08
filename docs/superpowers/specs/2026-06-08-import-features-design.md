# ImportFormItem 增强功能设计文档

## 概述

为问卷编辑器的"导入题目"功能增加两个特性：
1. **文档上传解析**：支持上传 Markdown、Word、PDF 文件，解析内容到输入框
2. **AI 优化问卷**：一键优化问卷格式和科学性，提升问卷质量

## 架构概览

```
┌─────────────────────────────────────────────────────────┐
│                   ImportFormItem Dialog                  │
│  [文本导入]  [上传文档]  [AI优化]  [清空]                 │
│  ┌─────────────────────────────────────────────────────┐│
│  │                    Textarea                          ││
│  └─────────────────────────────────────────────────────┘│
│  ┌─────────────────────┐  [取消]  [确定]                │
│  │     预览区           │                                │
│  └─────────────────────┘                                │
└─────────────────────────────────────────────────────────┘
         │              │              │
         ▼              ▼              ▼
┌─────────────────────────────────────────────────────────┐
│                    Backend APIs                          │
│  POST /user/form/import/parse-doc    (文档解析)          │
│  POST /user/form/import/ai-optimize  (AI 优化)          │
│  POST /user/form/item/batch/create   (已有，批量导入)    │
└─────────────────────────────────────────────────────────┘
         │
         ▼
┌─────────────────────────────────────────────────────────┐
│              AI Provider Abstraction                     │
│  AiProviderFactory → AiProvider (接口)                   │
│  ├── DeepSeekProvider                                    │
│  ├── OpenAiProvider                                      │
│  └── ...                                                 │
└─────────────────────────────────────────────────────────┘
         │
         ▼
┌─────────────────────────────────────────────────────────┐
│              Settings UI (系统配置页面 → AI设置 选项卡)   │
│  Provider 类型 / API Base URL / API Key / Model          │
└─────────────────────────────────────────────────────────┘
```

**核心原则**：
- 两个功能独立可用：可只上传文档不优化，也可直接粘贴文本后优化
- AI 通过 Provider 抽象接入，不硬编码任何模型
- 复用现有 tduck-ai 模块基础设施

## 后端设计

### 1. AI Provider 抽象

**目录结构**：
```
tduck-ai/src/main/java/com/tduck/cloud/ai/
├── provider/
│   ├── AiProvider.java              # 接口
│   ├── AiProviderConfig.java        # 配置 VO
│   ├── AiProviderFactory.java       # 工厂
│   ├── DeepSeekProvider.java        # DeepSeek 实现
│   ├── OpenAiProvider.java          # OpenAI 兼容实现
│   └── AiProviderEnum.java          # Provider 类型枚举
├── controller/
│   └── AiSettingsController.java    # AI 设置接口
├── prompt/
│   └── form-optimize-prompt.md      # AI 优化 prompt
```

**AiProvider 接口**：
```java
public interface AiProvider {
    AiChatResult chat(List<Message> messages, boolean json);
    Flux<AiChatResponse> chatFlux(List<Message> messages, boolean json);
    boolean testConnection();
}
```

**AiProviderConfig VO**：
```java
public class AiProviderConfig {
    private String providerType;  // deepseek, openai, custom
    private String baseUrl;
    private String apiKey;
    private String modelName;
}
```

**AiProviderFactory**：
- 从 `SysEnvConfigService` 读取配置（key: `aiProviderConfig`）
- 根据 `providerType` 创建对应的 Provider 实例
- 配置变更时刷新实例

**修改现有 AiConfiguration**：
- 移除硬编码的 DeepSeek 配置
- 改为从 Factory 获取 Provider

### 2. 文档解析服务

**新增依赖** (tduck-form/pom.xml)：
```xml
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

**DocumentParseService**：
```java
public interface DocumentParseService {
    String parseDocument(MultipartFile file) throws IOException;
}
```

**解析策略**：
| 格式 | 库 | 实现方式 |
|------|-----|---------|
| .pdf | Apache PDFBox | `PDFTextStripper.getText()` |
| .docx | Apache POI (已有) | `XWPFDocument` 段落提取 |
| .md | commonmark-java | `Parser.parse()` → 文本节点提取 |
| .txt | Java IO | `new String(bytes, charset)` |

**文件校验**：
- 白名单扩展名：.pdf, .doc, .docx, .md, .txt
- 大小限制：10MB
- MIME 类型校验

### 3. 新增 API 接口

**UserFormImportController.java**：
```java
@RestController
@RequestMapping("/user/form/import")
public class UserFormImportController {

    @Autowired
    private DocumentParseService documentParseService;
    @Autowired
    private AiProviderFactory aiProviderFactory;

    @PostMapping("/parse-doc")
    public Result<String> parseDocument(
            @RequestParam("file") MultipartFile file) {
        // 校验文件
        // 调用解析服务
        // 返回纯文本
    }

    @PostMapping("/ai-optimize")
    public Result<String> aiOptimize(
            @RequestBody AiOptimizeRequest request) {
        // 校验内容非空
        // 获取 AI Provider
        // 构建 prompt
        // 调用 AI
        // 返回优化后文本
    }
}
```

**AiOptimizeRequest**：
```java
public class AiOptimizeRequest {
    @NotBlank(message = "内容不能为空")
    private String content;
    private String formKey; // 可选
}
```

**AiSettingsController.java**：
```java
@RestController
@RequestMapping("/sys/config/ai")
public class AiSettingsController {

    @GetMapping
    public Result<AiProviderConfig> getConfig();

    @PostMapping
    public Result<Void> saveConfig(@RequestBody AiProviderConfig config);

    @PostMapping("/test")
    public Result<Boolean> testConnection();
}
```

### 4. AI 优化 Prompt

单次调用完成格式转换 + 科学性优化（不分阶段），减少延迟。

**form-optimize-prompt.md**：
```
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

### 5. 数据库存储

复用 `sys_env_config` 表：
| key | value (JSON) |
|-----|-------------|
| `aiProviderConfig` | `{"providerType":"deepseek","baseUrl":"https://api.deepseek.com/v1/","apiKey":"sk-xxx","modelName":"deepseek-chat"}` |

## 前端设计

前端项目路径：`D:\01-project\tduck\tduck-front`（仓库：https://github.com/JefferyRao/tduck-front）
后端项目路径：`D:\01-project\tduck\tduck-survey-form`

### 1. ImportFormItem 对话框改造

**改造后布局**：
```
┌──────────────────────────────────────────────────────────┐
│  导入题目                                        [全屏]  │
├──────────────────────────────────────────────────────────┤
│  [文本导入]  [导入帮助]                                    │
│  ┌─────────────────────────────────────────────────────┐ │
│  │ 工具栏: [上传文档▾] [AI优化] [清空]                   │ │
│  ├──────────────────────┬──────────────────────────────┤ │
│  │                      │                              │ │
│  │      Textarea        │        预览区                 │ │
│  │                      │                              │ │
│  └──────────────────────┴──────────────────────────────┘ │
│  状态栏: [就绪] 或 [解析中...] 或 [AI优化中... 60%]       │
│                                    [取消]  [确定]         │
└──────────────────────────────────────────────────────────┘
```

### 2. 新增组件/功能

**文件上传**：
- `el-upload` 组件，包装为按钮样式
- 拖拽上传支持
- 文件类型限制：.pdf, .doc, .docx, .md, .txt
- 上传到 `/user/form/import/parse-doc`
- 返回文本自动填入 textarea
- 自动触发 `handleSplitContent()` 更新预览

**AI 优化按钮**：
- 调用 `/user/form/import/ai-optimize`
- Loading 状态：按钮禁用 + 文字变为"优化中..."
- 优化完成后替换 textarea 内容
- 自动触发 `handleSplitContent()` 更新预览

**工具栏**：
- 三个按钮水平排列在 textarea 上方
- 上传文档：`el-upload` 包装为 `el-button`
- AI 优化：`el-button` + `:loading` 绑定
- 清空：`el-button`，点击清空 textarea

### 3. 设置页面

在系统配置页面新增 "AI设置" 选项卡：

**字段**：
- AI Provider 类型：下拉选择（DeepSeek / OpenAI / 自定义）
- API Base URL：文本输入
- API Key：密码输入框（带显示/隐藏切换）
- 模型名称：文本输入
- 测试连接按钮
- 保存按钮

**API 调用**：
- 加载：`GET /sys/config/ai`
- 测试：`POST /sys/config/ai/test`
- 保存：`POST /sys/config/ai`

## 数据流

### 文档上传流

```
用户选择文件 → 前端校验(类型/大小)
  → POST /user/form/import/parse-doc
  → 后端校验 → 根据扩展名选择解析器
  → 返回纯文本 → 前端填入 textarea → 更新预览
```

### AI 优化流

```
用户点击"AI优化" → 前端检查 textarea 非空
  → POST /user/form/import/ai-optimize {content, formKey}
  → 后端读取 AI Provider 配置 → 构建 prompt → 调用 Provider
  → 返回优化后文本 → 前端替换 textarea → 更新预览
```

### 设置流

```
页面加载 → GET /sys/config/ai → 填充表单
用户修改 → 测试连接 → POST /sys/config/ai/test
用户保存 → POST /sys/config/ai → 存入 DB
```

## 错误处理

### 文档解析错误

| 场景 | HTTP 状态码 | 提示信息 |
|------|-----------|---------|
| 文件类型不支持 | 400 | "仅支持 PDF/Word/Markdown/文本文件" |
| 文件过大 (>10MB) | 413 | "文件大小不能超过 10MB" |
| PDF 加密/无法解析 | 422 | "PDF 文件无法解析，请检查是否加密" |
| Word 文件损坏 | 422 | "Word 文件损坏，请重新上传" |
| 解析结果为空 | 200 | data 为空字符串 + msg "文档中未提取到有效文本" |

### AI 优化错误

| 场景 | HTTP 状态码 | 提示信息 |
|------|-----------|---------|
| 内容为空 | 400 | "请先输入或上传问卷内容" |
| AI 未配置 | 400 | "请先在系统配置中设置 AI 服务" |
| API Key 无效 | 401 | "AI 服务配置错误，请检查 API Key" |
| AI 调用超时 | 504 | "AI 服务响应超时，请稍后重试" |
| AI 返回格式错误 | 500 | "AI 返回内容格式异常，请重试" |

## 安全考虑

- API Key 存储在 DB 中，前端显示时掩码 `sk-***...***`
- 文件上传大小限制 10MB
- 文件类型白名单校验（前后端双重）
- AI 优化接口需要登录态（复用 token 认证）
- AI Provider 配置接口仅管理员可访问

## 实现范围

### 后端 (tduck-survey-form)
- [ ] AI Provider 抽象（接口 + Factory + DeepSeek/OpenAI 实现）
- [ ] AI 设置接口（读取/保存/测试）
- [ ] 文档解析服务（PDFBox + POI + commonmark）
- [ ] 文档解析接口
- [ ] AI 优化接口
- [ ] AI 优化 Prompt
- [ ] pom.xml 依赖添加

### 前端 (tduck-front)
- [ ] ImportFormItem 对话框改造（工具栏）
- [ ] 文件上传组件
- [ ] AI 优化按钮 + loading 状态
- [ ] AI 设置页面
- [ ] API 调用封装
