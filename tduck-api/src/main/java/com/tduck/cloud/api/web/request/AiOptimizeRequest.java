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
