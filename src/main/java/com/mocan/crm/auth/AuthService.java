package com.mocan.crm.auth;

import java.time.Clock;
import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mocan.crm.auth.dto.ChangePasswordRequest;
import com.mocan.crm.auth.dto.LoginRequest;
import com.mocan.crm.auth.dto.RefreshTokenRequest;
import com.mocan.crm.auth.dto.TokenResponse;
import com.mocan.crm.common.config.JwtProperties;
import com.mocan.crm.common.error.BusinessException;

/**
 * Đăng nhập, làm mới token (mỗi refresh token dùng một lần) và đăng xuất.
 */
@Service
public class AuthService {

	static final String INVALID_CREDENTIALS = "INVALID_CREDENTIALS";
	static final String ACCOUNT_DISABLED = "ACCOUNT_DISABLED";
	static final String INVALID_REFRESH_TOKEN = "INVALID_REFRESH_TOKEN";
	static final String INVALID_CURRENT_PASSWORD = "INVALID_CURRENT_PASSWORD";

	private final UserRepository userRepository;
	private final RefreshTokenRepository refreshTokenRepository;
	private final TokenService tokenService;
	private final PasswordEncoder passwordEncoder;
	private final JwtProperties jwtProperties;
	private final Clock clock;

	// Email không tồn tại vẫn chạy BCrypt một lần, để thời gian phản hồi không lộ email nào có tài khoản
	private final String dummyPasswordHash;

	AuthService(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository,
			TokenService tokenService, PasswordEncoder passwordEncoder, JwtProperties jwtProperties, Clock clock) {
		this.userRepository = userRepository;
		this.refreshTokenRepository = refreshTokenRepository;
		this.tokenService = tokenService;
		this.passwordEncoder = passwordEncoder;
		this.jwtProperties = jwtProperties;
		this.clock = clock;
		this.dummyPasswordHash = passwordEncoder.encode("dummy-password-for-timing");
	}

	@Transactional
	public TokenResponse login(LoginRequest request) {
		User user = userRepository.findByEmail(User.normalizeEmail(request.email())).orElse(null);
		if (user == null) {
			passwordEncoder.matches(request.password(), dummyPasswordHash);
			throw invalidCredentials();
		}
		if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
			throw invalidCredentials();
		}
		if (!user.isActive()) {
			throw new BusinessException(HttpStatus.FORBIDDEN, ACCOUNT_DISABLED, "Tài khoản đã bị khóa.");
		}
		return issueTokens(user, clock.instant());
	}

	// Không rollback khi ném BusinessException: lệnh thu hồi mọi phiên (lúc phát hiện token cũ bị dùng lại) phải được lưu
	@Transactional(noRollbackFor = BusinessException.class)
	public TokenResponse refresh(RefreshTokenRequest request) {
		Instant now = clock.instant();
		RefreshToken token = refreshTokenRepository.findByTokenHash(TokenHasher.sha256(request.refreshToken()))
				.orElseThrow(AuthService::invalidRefreshToken);

		if (token.isRevoked()) {
			// Token đã dùng rồi mà còn bị gửi lại: có thể đã bị lộ, thu hồi mọi phiên của người dùng này
			refreshTokenRepository.revokeAllActiveOfUser(token.getUser().getId(), now);
			throw invalidRefreshToken();
		}
		if (token.isExpired(now) || !token.getUser().isActive()) {
			throw invalidRefreshToken();
		}

		token.revoke(now);
		return issueTokens(token.getUser(), now);
	}

	// Luôn thành công (kể cả token sai hoặc đã thu hồi) để không lộ token nào còn hiệu lực
	@Transactional
	public void logout(RefreshTokenRequest request) {
		refreshTokenRepository.findByTokenHash(TokenHasher.sha256(request.refreshToken()))
				.ifPresent(token -> token.revoke(clock.instant()));
	}

	/**
	 * Người dùng tự đổi mật khẩu. Mọi phiên cũ (kể cả trên máy khác) bị thu hồi;
	 * trả về cặp token mới để phiên hiện tại dùng tiếp mà không phải đăng nhập lại.
	 */
	@Transactional
	public TokenResponse changePassword(Long userId, ChangePasswordRequest request) {
		User user = userRepository.findById(userId).orElseThrow(AuthService::invalidRefreshToken);
		if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, INVALID_CURRENT_PASSWORD,
					"Mật khẩu hiện tại không đúng.");
		}
		Instant now = clock.instant();
		user.changePasswordHash(passwordEncoder.encode(request.newPassword()));
		refreshTokenRepository.revokeAllActiveOfUser(userId, now);
		return issueTokens(user, now);
	}

	private TokenResponse issueTokens(User user, Instant now) {
		String accessToken = tokenService.createAccessToken(user, now);
		String refreshToken = tokenService.newRefreshToken();
		refreshTokenRepository.save(new RefreshToken(user, TokenHasher.sha256(refreshToken),
				now.plus(jwtProperties.refreshTokenTtl())));
		return new TokenResponse(accessToken, "Bearer", jwtProperties.accessTokenTtl().toSeconds(),
				refreshToken, jwtProperties.refreshTokenTtl().toSeconds());
	}

	private static BusinessException invalidCredentials() {
		return new BusinessException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS, "Email hoặc mật khẩu không đúng.");
	}

	private static BusinessException invalidRefreshToken() {
		return new BusinessException(HttpStatus.UNAUTHORIZED, INVALID_REFRESH_TOKEN,
				"Phiên đăng nhập không hợp lệ hoặc đã hết hạn, vui lòng đăng nhập lại.");
	}

}
