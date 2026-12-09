package com.mocan.crm.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TeamRequest(
		@Schema(example = "Nhóm kinh doanh Quận 1")
		@NotBlank @Size(max = 150)
		String name,

		@Schema(description = "Trưởng nhóm, phải là người dùng vai trò MANAGER đang hoạt động", example = "2")
		Long managerId,

		@Schema(description = "Chi nhánh của nhóm, phải đang hoạt động", example = "1")
		@NotNull
		Long storeId) {
}
