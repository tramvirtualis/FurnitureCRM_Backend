package com.mocan.crm.common.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Object storage nói giao thức S3, đọc từ {@code app.storage}. Local dùng MinIO trong docker-compose
 * (biến {@code MINIO_ENDPOINT}, {@code MINIO_ACCESS_KEY}, {@code MINIO_SECRET_KEY}, {@code MINIO_BUCKET}).
 */
@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(String endpoint, String accessKey, String secretKey, String bucket) {
}
