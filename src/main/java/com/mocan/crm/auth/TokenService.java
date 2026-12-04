package com.mocan.crm.auth;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import com.mocan.crm.common.config.JwtConfig;
import com.mocan.crm.common.config.JwtProperties;

import lombok.RequiredArgsConstructor;

/**
 * Tạo access token (JWT ký HS256) và refresh token (chuỗi ngẫu nhiên, không phải JWT).
 */
@Component
@RequiredArgsConstructor
class TokenService {

	private static final int REFRESH_TOKEN_BYTES = 32;

	private final JwtEncoder jwtEncoder;
	private final JwtProperties properties;
	private final SecureRandom secureRandom = new SecureRandom();

	String createAccessToken(User user, Instant now) {
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer(properties.issuer())
				.issuedAt(now)
				.expiresAt(now.plus(properties.accessTokenTtl()))
				.subject(String.valueOf(user.getId()))
				.claim("email", user.getEmail())
				.claim(JwtConfig.ROLE_CLAIM, user.getRole().name())
				.build();
		JwsHeader header = JwsHeader.with(JwtConfig.ALGORITHM).build();
		return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

	String newRefreshToken() {
		byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
		secureRandom.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

}
