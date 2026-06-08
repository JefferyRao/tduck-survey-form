package com.tduck.cloud.form.service.impl;

import cn.hutool.core.util.StrUtil;
import com.tduck.cloud.form.service.DocumentParseService;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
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
            ".pdf", ".docx", ".md", ".txt"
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
        // Strip markdown formatting to plain text
        String text = content
                .replaceAll("^#{1,6}\\s+", "")     // headers
                .replaceAll("\\*\\*(.+?)\\*\\*", "$1")  // bold
                .replaceAll("\\*(.+?)\\*", "$1")        // italic
                .replaceAll("__(.+?)__", "$1")          // bold
                .replaceAll("_(.+?)_", "$1")            // italic
                .replaceAll("~~(.+?)~~", "$1")          // strikethrough
                .replaceAll("`(.+?)`", "$1")            // inline code
                .replaceAll("```[\\s\\S]*?```", "")     // code blocks
                .replaceAll("!\\[.*?]\\(.*?\\)", "")    // images
                .replaceAll("\\[(.+?)]\\(.*?\\)", "$1") // links
                .replaceAll("^\\s*[-*+]\\s+", "")       // unordered lists
                .replaceAll("^\\s*\\d+\\.\\s+", "")     // ordered lists
                .replaceAll("^\\s*>\\s+", "")           // blockquotes
                .replaceAll("^---+$", "")               // horizontal rules
                .replaceAll("\\n{3,}", "\n\n");         // multiple newlines
        if (StrUtil.isBlank(text.trim())) {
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
