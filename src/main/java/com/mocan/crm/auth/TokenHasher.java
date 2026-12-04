package com.mocan.crm.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * SHA-256 (hex) của refresh token. Token gốc là chuỗi ngẫu nhiên 256 bit nên băm một lần là đủ,
 * không cần BCrypt; DB lộ ra cũng không dùng lại được token.
 */
final class TokenHasher {

	private TokenHasher() {
	}

	static String sha256(String token) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("JVM không hỗ trợ SHA-256", e);
		}
	}

}
