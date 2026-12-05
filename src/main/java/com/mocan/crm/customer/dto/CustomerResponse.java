package com.mocan.crm.customer.dto;

import java.time.Instant;

import com.mocan.crm.customer.CustomerSource;
import com.mocan.crm.customer.CustomerStatus;

import io.swagger.v3.oas.annotations.media.Schema;

public record CustomerResponse(
		Long id,
		String fullName,
		@Schema(description = "Đã chuẩn hóa về dạng 0xxxxxxxxx", example = "0912345678")
		String phone,
		String email,
		String address,
		CustomerSource source,
		CustomerStatus status,
		@Schema(description = "null nếu khách chưa được chia cho sale nào")
		Long ownerId,
		String ownerName,
		Instant createdAt,
		Instant updatedAt) {
}
