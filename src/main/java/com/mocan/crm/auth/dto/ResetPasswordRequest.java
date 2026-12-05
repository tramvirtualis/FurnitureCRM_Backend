package com.mocan.crm.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * ADMIN đặt lại mật khẩu cho nhân viên (quên mật khẩu).
 */
public record ResetPasswordRequest(
		@Schema(example = "Mocan@2026")
		@NotBlank @Size(min = 8, max = 128)
		String newPassword) {
}
