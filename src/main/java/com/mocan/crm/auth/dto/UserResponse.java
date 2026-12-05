package com.mocan.crm.auth.dto;

import java.time.Instant;

import com.mocan.crm.auth.Role;

import io.swagger.v3.oas.annotations.media.Schema;

public record UserResponse(
		@Schema(example = "1")
		Long id,

		@Schema(example = "admin@mocan.local")
		String email,

		@Schema(example = "Quản trị viên")
		String fullName,

		@Schema(example = "ADMIN")
		Role role,

		@Schema(description = "Nhóm của người dùng, null nếu chưa thuộc nhóm nào")
		Long teamId,

		@Schema(example = "Nhóm kinh doanh Quận 1")
		String teamName,

		boolean active,

		Instant createdAt) {
}
