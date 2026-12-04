package com.mocan.crm.common.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Các origin frontend được gọi API, đọc từ {@code app.cors.allowed-origins}
 * (biến môi trường {@code APP_CORS_ALLOWED_ORIGINS}, nhiều origin cách nhau bằng dấu phẩy).
 */
@ConfigurationProperties(prefix = "app.cors")
public record CorsProperties(List<String> allowedOrigins) {

	public CorsProperties {
		allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
	}

}
