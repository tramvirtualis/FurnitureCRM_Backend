package com.mocan.crm.common.config;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình JWT, đọc từ {@code app.security.jwt}.
 *
 * @param secret          khóa ký HS256, chuỗi bất kỳ dài tối thiểu 32 ký tự (biến môi trường {@code JWT_SECRET})
 * @param issuer          giá trị {@code iss} ghi vào token và kiểm tra khi nhận token
 * @param accessTokenTtl  thời hạn access token
 * @param refreshTokenTtl thời hạn refresh token
 */
@ConfigurationProperties(prefix = "app.security.jwt")
public record JwtProperties(String secret, String issuer, Duration accessTokenTtl, Duration refreshTokenTtl) {

	// HS256 cần khóa ít nhất 256 bit
	private static final int MIN_SECRET_BYTES = 32;

	public JwtProperties {
		if (secret == null || secret.isBlank()) {
			throw new IllegalStateException("Thiếu app.security.jwt.secret (biến môi trường JWT_SECRET)");
		}
		if (secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
			throw new IllegalStateException("JWT_SECRET phải dài ít nhất 32 ký tự");
		}
		issuer = issuer == null || issuer.isBlank() ? "furniture-crm" : issuer;
		accessTokenTtl = accessTokenTtl == null ? Duration.ofMinutes(15) : accessTokenTtl;
		refreshTokenTtl = refreshTokenTtl == null ? Duration.ofDays(14) : refreshTokenTtl;
	}

	public SecretKey secretKey() {
		return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
	}

}
