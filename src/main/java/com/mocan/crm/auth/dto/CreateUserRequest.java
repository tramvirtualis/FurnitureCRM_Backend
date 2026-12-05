package com.mocan.crm.auth.dto;

import com.mocan.crm.auth.Role;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
		@Schema(example = "sale.lan@mocan.vn")
		@NotBlank @Email @Size(max = 255)
		String email,

		@Schema(example = "Nguyễn Thị Lan")
		@NotBlank @Size(max = 150)
		String fullName,

		@Schema(example = "SALE")
		@NotNull
		Role role,

		@Schema(description = "Nhóm của nhân viên; bỏ trống nếu chưa thuộc nhóm nào", example = "1")
		Long teamId,

		@Schema(description = "Mật khẩu ban đầu, nhân viên nên tự đổi sau khi đăng nhập", example = "Mocan@2026")
		@NotBlank @Size(min = 8, max = 128)
		String password) {
}
