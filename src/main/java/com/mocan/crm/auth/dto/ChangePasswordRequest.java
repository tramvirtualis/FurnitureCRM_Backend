package com.mocan.crm.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Người dùng tự đổi mật khẩu của mình.
 */
public record ChangePasswordRequest(
		@NotBlank @Size(max = 128)
		String currentPassword,

		@Schema(example = "MatKhauMoi@2026")
		@NotBlank @Size(min = 8, max = 128)
		String newPassword) {
}
