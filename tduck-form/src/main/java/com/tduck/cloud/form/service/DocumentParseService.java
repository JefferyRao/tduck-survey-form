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
