package com.yun.aiinterview.service;

import com.yun.aiinterview.handler.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * 文件处理服务：哈希计算与文本解析，统一交由 Spring 管理。
 * 纯文本 / PDF 走轻量专用解析（避免 Tika 对非压缩流误判）；doc/docx 走 Tika。
 */
@Service
@Slf4j
public class FileService {

    private static final String HASH_ALGORITHM = "SHA-256";

    /* ==================== 哈希计算 ==================== */

    public String calculateHash(MultipartFile file) {
        try {
            return calculateHash(file.getBytes());
        } catch (IOException e) {
            log.error("读取文件内容失败", e);
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "计算文件哈希失败");
        }
    }

    public String calculateHash(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance(HASH_ALGORITHM);
            //计算出字节数组（32 字节，二进制）。
            byte[] hashBytes = digest.digest(data);
            return bytesToHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            log.error("哈希算法不支持: {}", HASH_ALGORITHM, e);
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "计算文件哈希失败");
        }
    }

    //  将字节数组转换为十六进制字符串
    private String bytesToHex(byte[] bytes) {
        StringBuilder result = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            result.append(String.format("%02x", b));
        }
        return result.toString();
    }

    /* ==================== 文本解析 ==================== */

    public String parseText(MultipartFile file) {
        try {
            String filename = file.getOriginalFilename();
            String ext = extensionOf(filename);
            // 常见纯文本格式直接按 UTF-8 读取，避免 Tika 把普通文本当压缩包探测
            if ("txt".equals(ext) || "md".equals(ext) || "markdown".equals(ext)) {
                try (InputStream in = file.getInputStream()) {
                    return new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
            if ("html".equals(ext) || "htm".equals(ext)) {
                try (InputStream in = file.getInputStream()) {
                    return stripHtml(new String(in.readAllBytes(), StandardCharsets.UTF_8));
                }
            }
            if ("pdf".equals(ext)) {
                return parsePdf(file.getBytes());
            }
            return parseWithTika(file.getInputStream(), filename);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("解析文件失败: {}", file.getOriginalFilename(), e);
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "解析文件失败: " + file.getOriginalFilename());
        }
    }

    private String parsePdf(byte[] bytes) throws IOException {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            return new PDFTextStripper().getText(document);
        }
    }

    private String parseWithTika(InputStream inputStream, String filename) {
        AutoDetectParser parser = new AutoDetectParser();
        BodyContentHandler handler = new BodyContentHandler(-1);
        Metadata metadata = new Metadata();
        if (filename != null && !filename.isBlank()) {
            metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY, filename);
        }
        try (TikaInputStream stream = TikaInputStream.get(inputStream)) {
            parser.parse(stream, handler, metadata);
            return handler.toString();
        } catch (Exception e) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "解析文件失败: " + filename);
        }
    }

    private String stripHtml(String html) {
        return html
                .replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ")
                .replaceAll("(?i)<br\\s*/?>", "\n")
                .replaceAll("(?i)</(p|div|li|tr|h[1-6])>", "\n")
                .replaceAll("<[^>]+>", " ")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replaceAll("[ \\t\\x0B\\f\\r]+", " ")
                .replaceAll("\\n\\s*\\n+", "\n")
                .trim();
    }

    private static String extensionOf(String filename) {
        if (filename == null || filename.lastIndexOf('.') == -1) return "";
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }
}