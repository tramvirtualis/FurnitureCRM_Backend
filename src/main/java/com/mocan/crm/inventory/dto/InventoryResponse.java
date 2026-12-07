package com.mocan.crm.inventory.dto;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Tồn của một biến thể tại một kho. Thông tin sản phẩm là null nếu biến thể đã bị xóa.
 */
public record InventoryResponse(
		Long warehouseId,
		@Schema(example = "Showroom Quận 1")
		String warehouseName,
		Long variantId,
		Long productId,
		@Schema(example = "Sofa góc Elba")
		String productName,
		@Schema(example = "SF-ELBA-XAM")
		String sku,
		@Schema(example = "Xám, 2m4")
		String variantName,
		@Schema(description = "Số đang có trong kho", example = "7")
		int onHand,
		@Schema(description = "Số đã giữ cho đơn chưa giao", example = "2")
		int reserved,
		@Schema(description = "Có thể bán = onHand - reserved", example = "5")
		int available,
		Instant updatedAt) {
}
