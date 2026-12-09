package com.mocan.crm.order.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.mocan.crm.order.OrderStatus;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Một dòng trong danh sách đơn, không kèm các dòng hàng.
 */
public record OrderSummaryResponse(
		Long id,
		@Schema(example = "DH000123")
		String code,
		Long customerId,
		String customerName,
		Long ownerId,
		String ownerName,
		Long storeId,
		String storeName,
		OrderStatus status,
		@Schema(example = "27500000")
		BigDecimal total,
		Instant createdAt,
		Instant updatedAt) {
}
