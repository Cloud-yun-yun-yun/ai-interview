package com.yun.aiinterview.service;

import com.yun.aiinterview.handler.BusinessException;
import io.minio.BucketExistsArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.http.Method;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.concurrent.TimeUnit;

/**
 * MinIO 对象存储：企业面试录像上传。
 * 地址 / 密钥 / 桶名来自 application.yaml，其中密钥从本机环境变量 MINIO_ACCESSKEY / MINIO_SECRETKEY 读取；
 * 未配置密钥时启动不报错，真正上传时给出明确提示。
 */
@Service
@Slf4j
public class MinioStorageService {

    /** 分片大小 10MB：录像通常十几到几十 MB，避免过小分片产生过多请求 */
    private static final long PART_SIZE = 10L * 1024 * 1024;

    @Value("${minio.endpoint:http://localhost:9000}")
    private String endpoint;

    @Value("${minio.access-key:}")
    private String accessKey;

    @Value("${minio.secret-key:}")
    private String secretKey;

    @Value("${minio.bucket:ai-interview}")
    private String bucket;

    private volatile MinioClient client;
    private volatile boolean bucketReady;

    private MinioClient client() {
        if (accessKey == null || accessKey.isBlank() || secretKey == null || secretKey.isBlank()) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "对象存储（MinIO）未配置：请设置本机环境变量 MINIO_ACCESSKEY 与 MINIO_SECRETKEY");
        }
        if (client == null) {
            synchronized (this) {
                if (client == null) {
                    client = MinioClient.builder()
                            .endpoint(endpoint)
                            .credentials(accessKey, secretKey)
                            .build();
                }
            }
        }
        return client;
    }

    private void ensureBucket(MinioClient mc) throws Exception {
        if (bucketReady) {
            return;
        }
        synchronized (this) {
            if (bucketReady) {
                return;
            }
            boolean exists = mc.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
            if (!exists) {
                mc.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
                log.info("MinIO 存储桶已创建：{}", bucket);
            }
            bucketReady = true;
        }
    }

    /** 上传一个文件到指定对象键（同键覆盖） */
    public void upload(String objectKey, MultipartFile file) {
        MinioClient mc = client();
        String contentType = file.getContentType();
        if (contentType == null || contentType.isBlank()) {
            contentType = "application/octet-stream";
        }
        try {
            ensureBucket(mc);
            try (InputStream in = file.getInputStream()) {
                mc.putObject(PutObjectArgs.builder()
                        .bucket(bucket)
                        .object(objectKey)
                        .stream(in, file.getSize(), PART_SIZE)
                        .contentType(contentType)
                        .build());
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("MinIO 上传失败：bucket={}, objectKey={}", bucket, objectKey, e);
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "录像上传失败：" + e.getMessage());
        }
        log.info("MinIO 上传完成：bucket={}, objectKey={}, size={}", bucket, objectKey, file.getSize());
    }

    /** 生成对象的临时访问地址（GET 预签名），管理端播放 / 下载面试录像用 */
    public String presignedGetUrl(String objectKey, int expirySeconds) {
        MinioClient mc = client();
        try {
            return mc.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET)
                    .bucket(bucket)
                    .object(objectKey)
                    .expiry(expirySeconds, TimeUnit.SECONDS)
                    .build());
        } catch (Exception e) {
            log.error("MinIO 生成预签名地址失败：bucket={}, objectKey={}", bucket, objectKey, e);
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "生成录像访问地址失败：" + e.getMessage());
        }
    }

    /** 删除对象（不存在时 MinIO 也视为成功，调用方可不做存在性预判） */
    public void removeObject(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return;
        }
        MinioClient mc = client();
        try {
            mc.removeObject(RemoveObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .build());
            log.info("MinIO 对象已删除：bucket={}, objectKey={}", bucket, objectKey);
        } catch (Exception e) {
            log.error("MinIO 删除对象失败：bucket={}, objectKey={}", bucket, objectKey, e);
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "删除录像失败：" + e.getMessage());
        }
    }
}