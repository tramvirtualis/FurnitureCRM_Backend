package com.mocan.crm.inventory.dto;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

public record WarehouseResponse(
		Long id,
		@Schema(example = "Q1")
		String code,
		@Schema(example = "Showroom Quận 1")
		String name,
		String address,
		@Schema(description = "null: kho tổng, không thuộc chi nhánh nào")
		Long storeId,
		String storeName,
		@Schema(description = "false: đã ngừng dùng, không nhập xuất được nữa")
		boolean active,
		Instant createdAt,
		Instant updatedAt) {
}
