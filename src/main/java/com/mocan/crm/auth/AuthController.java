package com.mocan.crm.auth;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mocan.crm.auth.dto.LoginRequest;
import com.mocan.crm.auth.dto.RefreshTokenRequest;
import com.mocan.crm.auth.dto.TokenResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Đăng nhập, làm mới token, đăng xuất")
@SecurityRequirements // Các endpoint này không cần access token
class AuthController {

	private final AuthService authService;

	@PostMapping("/login")
	@Operation(summary = "Đăng nhập bằng email và mật khẩu",
			description = "Trả về access token (JWT) và refresh token.")
	@ApiResponse(responseCode = "200", description = "Đăng nhập thành công")
	@ApiResponse(responseCode = "401", description = "Sai email hoặc mật khẩu (code INVALID_CREDENTIALS)")
	@ApiResponse(responseCode = "403", description = "Tài khoản bị khóa (code ACCOUNT_DISABLED)")
	TokenResponse login(@Valid @RequestBody LoginRequest request) {
		return authService.login(request);
	}

	@PostMapping("/refresh")
	@Operation(summary = "Lấy cặp token mới bằng refresh token",
			description = "Refresh token chỉ dùng được một lần. Gửi lại token đã dùng sẽ thu hồi mọi phiên của tài khoản.")
	@ApiResponse(responseCode = "200", description = "Cấp token mới thành công")
	@ApiResponse(responseCode = "401", description = "Refresh token sai, hết hạn hoặc đã dùng (code INVALID_REFRESH_TOKEN)")
	TokenResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
		return authService.refresh(request);
	}

	@PostMapping("/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Đăng xuất", description = "Thu hồi refresh token. Luôn trả 204 kể cả khi token không còn hiệu lực.")
	@ApiResponse(responseCode = "204", description = "Đã đăng xuất")
	void logout(@Valid @RequestBody RefreshTokenRequest request) {
		authService.logout(request);
	}

}
