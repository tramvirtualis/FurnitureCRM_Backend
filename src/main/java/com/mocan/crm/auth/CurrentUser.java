package com.mocan.crm.auth;

import org.springframework.security.oauth2.jwt.Jwt;

import com.mocan.crm.common.config.JwtConfig;

/**
 * Người đang gọi API, đọc từ access token. Controller lấy bằng {@code CurrentUser.from(jwt)}
 * với {@code @AuthenticationPrincipal Jwt jwt}.
 */
public record CurrentUser(Long id, Role role) {

	public static CurrentUser from(Jwt jwt) {
		return new CurrentUser(Long.valueOf(jwt.getSubject()), Role.valueOf(jwt.getClaimAsString(JwtConfig.ROLE_CLAIM)));
	}

	public boolean is(Role expected) {
		return role == expected;
	}

}
