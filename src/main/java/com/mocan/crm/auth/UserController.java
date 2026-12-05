package com.mocan.crm.auth;

import java.net.URI;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mocan.crm.auth.dto.ChangePasswordRequest;
import com.mocan.crm.auth.dto.CreateUserRequest;
import com.mocan.crm.auth.dto.ResetPasswordRequest;
import com.mocan.crm.auth.dto.TokenResponse;
import com.mocan.crm.auth.dto.UpdateUserRequest;
import com.mocan.crm.auth.dto.UserResponse;
import com.mocan.crm.auth.dto.UserSearchRequest;
import com.mocan.crm.common.web.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "Tài khoản nhân viên")
class UserController {

	private final UserService userService;
	private final UserManagementService userManagementService;
	private final AuthService authService;

	@GetMapping("/me")
	@Operation(summary = "Thông tin người dùng đang đăng nhập")
	@ApiResponse(responseCode = "200", description = "Thông tin tài khoản")
	@ApiResponse(responseCode = "401", description = "Thiếu hoặc sai access token (code UNAUTHORIZED)")
	UserResponse me(@AuthenticationPrincipal Jwt jwt) {
		return userService.getProfile(Long.valueOf(jwt.getSubject()));
	}

	@PostMapping("/me/password")
	@Operation(summary = "Tự đổi mật khẩu",
			description = "Thu hồi mọi phiên đăng nhập cũ và trả cặp token mới cho phiên hiện tại.")
	@ApiResponse(responseCode = "200", description = "Đã đổi mật khẩu, kèm token mới")
	@ApiResponse(responseCode = "400", description = "Sai mật khẩu hiện tại (code INVALID_CURRENT_PASSWORD)")
	TokenResponse changePassword(@Valid @RequestBody ChangePasswordRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		return authService.changePassword(Long.valueOf(jwt.getSubject()), request);
	}

	@GetMapping
	@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
	@Operation(summary = "Danh sách nhân viên, có lọc và phân trang",
			description = "ADMIN thấy tất cả; MANAGER chỉ thấy thành viên các nhóm mình quản lý. Sắp xếp theo tên.")
	@ApiResponse(responseCode = "200", description = "Một trang nhân viên")
	PageResponse<UserResponse> search(@Valid @ParameterObject @ModelAttribute UserSearchRequest search,
			@AuthenticationPrincipal Jwt jwt) {
		return userManagementService.search(search, CurrentUser.from(jwt));
	}

	@GetMapping("/{id}")
	@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
	@Operation(summary = "Chi tiết một nhân viên")
	@ApiResponse(responseCode = "404", description = "Không có hoặc ngoài phạm vi được xem (code USER_NOT_FOUND)")
	UserResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
		return userManagementService.get(id, CurrentUser.from(jwt));
	}

	@PostMapping
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Thêm nhân viên")
	@ApiResponse(responseCode = "201", description = "Đã tạo, header Location trỏ tới tài khoản mới")
	@ApiResponse(responseCode = "409", description = "Trùng email (code EMAIL_EXISTS)")
	@ApiResponse(responseCode = "422", description = "Nhóm không tồn tại (code INVALID_TEAM)")
	ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
		UserResponse created = userManagementService.create(request);
		return ResponseEntity.created(URI.create("/api/v1/users/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Sửa thông tin, vai trò, nhóm của nhân viên")
	@ApiResponse(responseCode = "200", description = "Đã cập nhật")
	@ApiResponse(responseCode = "409", description = "Trùng email (EMAIL_EXISTS) hoặc hạ quyền ADMIN cuối cùng (LAST_ADMIN)")
	UserResponse update(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest request) {
		return userManagementService.update(id, request);
	}

	@PostMapping("/{id}/deactivate")
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Khóa tài khoản", description = "Không đăng nhập được nữa; mọi phiên đang mở bị thu hồi.")
	@ApiResponse(responseCode = "200", description = "Đã khóa")
	@ApiResponse(responseCode = "409", description = "Tự khóa mình (CANNOT_DEACTIVATE_SELF) hoặc khóa ADMIN cuối cùng (LAST_ADMIN)")
	UserResponse deactivate(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
		return userManagementService.deactivate(id, CurrentUser.from(jwt));
	}

	@PostMapping("/{id}/activate")
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Mở khóa tài khoản")
	@ApiResponse(responseCode = "200", description = "Đã mở khóa")
	UserResponse activate(@PathVariable Long id) {
		return userManagementService.activate(id);
	}

	@PostMapping("/{id}/reset-password")
	@PreAuthorize("hasRole('ADMIN')")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Đặt lại mật khẩu cho nhân viên", description = "Các phiên đăng nhập cũ của nhân viên bị thu hồi.")
	@ApiResponse(responseCode = "204", description = "Đã đặt lại")
	void resetPassword(@PathVariable Long id, @Valid @RequestBody ResetPasswordRequest request) {
		userManagementService.resetPassword(id, request);
	}

}
