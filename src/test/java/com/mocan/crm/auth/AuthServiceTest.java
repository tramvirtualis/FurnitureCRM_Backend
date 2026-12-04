package com.mocan.crm.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.mocan.crm.auth.dto.LoginRequest;
import com.mocan.crm.auth.dto.RefreshTokenRequest;
import com.mocan.crm.auth.dto.TokenResponse;
import com.mocan.crm.common.config.JwtProperties;
import com.mocan.crm.common.error.BusinessException;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

	private static final Instant NOW = Instant.parse("2026-12-05T08:00:00Z");
	private static final String PASSWORD = "Secret@123";

	@Mock
	private UserRepository userRepository;
	@Mock
	private RefreshTokenRepository refreshTokenRepository;
	@Mock
	private TokenService tokenService;

	// Độ mạnh 4 cho test chạy nhanh
	private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
	private final JwtProperties jwtProperties = new JwtProperties("uvRnsI8ugP9+T3UpPD8PHNpM7GeAifQfaIwq/Ibq8ac=",
			"furniture-crm", Duration.ofMinutes(15), Duration.ofDays(14));

	private AuthService authService;
	private User user;

	@BeforeEach
	void setUp() {
		authService = new AuthService(userRepository, refreshTokenRepository, tokenService, passwordEncoder,
				jwtProperties, Clock.fixed(NOW, ZoneOffset.UTC));
		user = new User("Sale@Mocan.vn", passwordEncoder.encode(PASSWORD), "Nguyễn Văn A", Role.SALE);
		ReflectionTestUtils.setField(user, "id", 7L);
	}

	@Test
	void shouldIssueTokens_whenCredentialsAreValid() {
		when(userRepository.findByEmail("sale@mocan.vn")).thenReturn(Optional.of(user));
		when(tokenService.createAccessToken(user, NOW)).thenReturn("access-token");
		when(tokenService.newRefreshToken()).thenReturn("raw-refresh");

		TokenResponse response = authService.login(new LoginRequest("  SALE@mocan.vn ", PASSWORD));

		assertThat(response.accessToken()).isEqualTo("access-token");
		assertThat(response.refreshToken()).isEqualTo("raw-refresh");
		assertThat(response.expiresIn()).isEqualTo(900);
		ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
		verify(refreshTokenRepository).save(saved.capture());
		// Chỉ lưu hash, không lưu token gốc
		assertThat(saved.getValue().getTokenHash()).isEqualTo(TokenHasher.sha256("raw-refresh"));
		assertThat(saved.getValue().getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(14)));
	}

	@Test
	void shouldRejectLogin_whenPasswordIsWrong() {
		when(userRepository.findByEmail("sale@mocan.vn")).thenReturn(Optional.of(user));

		assertThatThrownBy(() -> authService.login(new LoginRequest("sale@mocan.vn", "wrong")))
				.isInstanceOfSatisfying(BusinessException.class, e -> {
					assertThat(e.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
					assertThat(e.getCode()).isEqualTo(AuthService.INVALID_CREDENTIALS);
				});
		verify(refreshTokenRepository, never()).save(any());
	}

	@Test
	void shouldRejectLoginWithSameError_whenEmailIsUnknown() {
		when(userRepository.findByEmail(anyString())).thenReturn(Optional.empty());

		assertThatThrownBy(() -> authService.login(new LoginRequest("ghost@mocan.vn", PASSWORD)))
				.isInstanceOfSatisfying(BusinessException.class,
						e -> assertThat(e.getCode()).isEqualTo(AuthService.INVALID_CREDENTIALS));
	}

	@Test
	void shouldRejectLogin_whenAccountIsDisabled() {
		user.deactivate();
		when(userRepository.findByEmail("sale@mocan.vn")).thenReturn(Optional.of(user));

		assertThatThrownBy(() -> authService.login(new LoginRequest("sale@mocan.vn", PASSWORD)))
				.isInstanceOfSatisfying(BusinessException.class, e -> {
					assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
					assertThat(e.getCode()).isEqualTo(AuthService.ACCOUNT_DISABLED);
				});
	}

	@Test
	void shouldRevokeOldTokenAndIssueNewOne_whenRefreshing() {
		RefreshToken current = new RefreshToken(user, TokenHasher.sha256("old"), NOW.plus(Duration.ofDays(1)));
		when(refreshTokenRepository.findByTokenHash(TokenHasher.sha256("old"))).thenReturn(Optional.of(current));
		when(tokenService.createAccessToken(user, NOW)).thenReturn("new-access");
		when(tokenService.newRefreshToken()).thenReturn("new-refresh");

		TokenResponse response = authService.refresh(new RefreshTokenRequest("old"));

		assertThat(current.getRevokedAt()).isEqualTo(NOW);
		assertThat(response.refreshToken()).isEqualTo("new-refresh");
		verify(refreshTokenRepository).save(any(RefreshToken.class));
	}

	@Test
	void shouldRevokeAllSessions_whenUsedRefreshTokenIsSentAgain() {
		RefreshToken used = new RefreshToken(user, TokenHasher.sha256("used"), NOW.plus(Duration.ofDays(1)));
		used.revoke(NOW.minusSeconds(60));
		when(refreshTokenRepository.findByTokenHash(TokenHasher.sha256("used"))).thenReturn(Optional.of(used));

		assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest("used")))
				.isInstanceOfSatisfying(BusinessException.class,
						e -> assertThat(e.getCode()).isEqualTo(AuthService.INVALID_REFRESH_TOKEN));
		verify(refreshTokenRepository).revokeAllActiveOfUser(eq(7L), eq(NOW));
		verify(refreshTokenRepository, never()).save(any());
	}

	@Test
	void shouldRejectRefresh_whenTokenIsExpired() {
		RefreshToken expired = new RefreshToken(user, TokenHasher.sha256("expired"), NOW);
		when(refreshTokenRepository.findByTokenHash(TokenHasher.sha256("expired"))).thenReturn(Optional.of(expired));

		assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest("expired")))
				.isInstanceOfSatisfying(BusinessException.class,
						e -> assertThat(e.getCode()).isEqualTo(AuthService.INVALID_REFRESH_TOKEN));
		verify(refreshTokenRepository, never()).save(any());
	}

	@Test
	void shouldRejectRefresh_whenTokenIsUnknown() {
		when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

		assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest("nope")))
				.isInstanceOfSatisfying(BusinessException.class,
						e -> assertThat(e.getCode()).isEqualTo(AuthService.INVALID_REFRESH_TOKEN));
	}

	@Test
	void shouldRevokeToken_whenLoggingOut() {
		RefreshToken current = new RefreshToken(user, TokenHasher.sha256("live"), NOW.plus(Duration.ofDays(1)));
		when(refreshTokenRepository.findByTokenHash(TokenHasher.sha256("live"))).thenReturn(Optional.of(current));

		authService.logout(new RefreshTokenRequest("live"));

		assertThat(current.isRevoked()).isTrue();
	}

}
