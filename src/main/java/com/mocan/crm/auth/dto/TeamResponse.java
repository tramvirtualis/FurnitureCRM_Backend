package com.mocan.crm.auth.dto;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

public record TeamResponse(
		Long id,

		@Schema(example = "Nhóm kinh doanh Quận 1")
		String name,

		@Schema(description = "null nếu nhóm chưa có trưởng nhóm")
		Long managerId,

		String managerName,

		Long storeId,

		String storeName,

		@Schema(description = "Số nhân viên thuộc nhóm", example = "5")
		long memberCount,

		Instant createdAt) {
}
