package com.mocan.crm.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Dùng cho cả làm mới token và đăng xuất.
 */
public record RefreshTokenRequest(
		@Schema(description = "Refresh token nhận được khi đăng nhập hoặc lần làm mới trước",
				example = "q8W3m0e8gq2J5tq0uYF9kQ2v7S3o1nA6bX4cD5eF6gH")
		@NotBlank @Size(max = 200)
		String refreshToken) {
}
