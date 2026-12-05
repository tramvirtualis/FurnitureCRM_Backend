package com.mocan.crm.support;

import java.time.Instant;

import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import com.mocan.crm.common.config.JwtConfig;
import com.mocan.crm.common.config.JwtProperties;

/**
 * Tạo access token hợp lệ cho người dùng có sẵn trong DB, để test API không phải gọi đăng nhập.
 */
public final class TestTokens {

	private TestTokens() {
	}

	public static String accessToken(JwtEncoder encoder, JwtProperties properties, long userId, String role) {
		Instant now = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer(properties.issuer())
				.issuedAt(now)
				.expiresAt(now.plus(properties.accessTokenTtl()))
				.subject(String.valueOf(userId))
				.claim(JwtConfig.ROLE_CLAIM, role)
				.build();
		return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(JwtConfig.ALGORITHM).build(), claims))
				.getTokenValue();
	}

}
