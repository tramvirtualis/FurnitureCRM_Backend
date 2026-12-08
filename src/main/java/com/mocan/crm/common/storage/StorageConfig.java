package com.mocan.crm.common.storage;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.minio.MinioClient;

@Configuration
class StorageConfig {

	// Chỉ dựng client, chưa kết nối; storage chưa chạy thì app vẫn khởi động được
	@Bean
	MinioClient minioClient(StorageProperties properties) {
		return MinioClient.builder()
				.endpoint(properties.endpoint())
				.credentials(properties.accessKey(), properties.secretKey())
				.build();
	}

}
