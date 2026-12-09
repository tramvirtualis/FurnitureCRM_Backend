package com.mocan.crm.store.dto;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

public record StoreResponse(
		Long id,
		@Schema(example = "HCM-Q7")
		String code,
		@Schema(example = "Showroom Quận 7")
		String name,
		String address,
		String phone,
		String openingHours,
		@Schema(description = "false: đã ngừng hoạt động, không gắn được cho kho, nhóm, đơn, dự án mới")
		boolean active,
		Instant createdAt,
		Instant updatedAt) {
}
