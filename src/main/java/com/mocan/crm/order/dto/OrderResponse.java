package com.mocan.crm.order.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.mocan.crm.order.OrderStatus;

import io.swagger.v3.oas.annotations.media.Schema;

public record OrderResponse(
		Long id,
		@Schema(description = "Mã đơn hiển thị", example = "DH000123")
		String code,
		Long customerId,
		@Schema(description = "null nếu khách đã bị xóa")
		String customerName,
		Long ownerId,
		String ownerName,
		Long storeId,
		String storeName,
		OrderStatus status,
		@Schema(description = "Tổng các dòng", example = "27700000")
		BigDecimal subtotal,
		@Schema(description = "Giảm giá trên tổng đơn", example = "200000")
		BigDecimal discount,
		@Schema(description = "subtotal - discount", example = "27500000")
		BigDecimal total,
		String note,
		String cancelReason,
		List<OrderLineResponse> lines,
		Long createdById,
		String createdByName,
		Instant confirmedAt,
		Instant deliveredAt,
		Instant cancelledAt,
		Instant createdAt,
		Instant updatedAt) {
}
