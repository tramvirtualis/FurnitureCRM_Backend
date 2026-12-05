package com.mocan.crm.auth.dto;

import com.mocan.crm.auth.Role;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Sửa thông tin nhân viên. Mật khẩu đổi riêng qua reset-password; khóa / mở khóa qua deactivate / activate.
 */
public record UpdateUserRequest(
		@Schema(example = "sale.lan@mocan.vn")
		@NotBlank @Email @Size(max = 255)
		String email,

		@Schema(example = "Nguyễn Thị Lan")
		@NotBlank @Size(max = 150)
		String fullName,

		@Schema(example = "SALE")
		@NotNull
		Role role,

		@Schema(description = "null là bỏ khỏi nhóm", example = "1")
		Long teamId) {
}
