package com.mocan.crm.auth;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mocan.crm.auth.dto.UserResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "Người dùng nội bộ")
class UserController {

	private final UserService userService;

	@GetMapping("/me")
	@Operation(summary = "Thông tin người dùng đang đăng nhập")
	@ApiResponse(responseCode = "200", description = "Thông tin tài khoản")
	@ApiResponse(responseCode = "401", description = "Thiếu hoặc sai access token (code UNAUTHORIZED)")
	UserResponse me(@AuthenticationPrincipal Jwt jwt) {
		return userService.getProfile(Long.valueOf(jwt.getSubject()));
	}

}
