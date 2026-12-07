package com.mocan.crm.inventory.dto;

import java.time.Instant;

import com.mocan.crm.inventory.StockMovementType;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Một dòng thẻ kho. Thông tin sản phẩm là null nếu biến thể đã bị xóa.
 */
public record StockMovementResponse(
		Long id,
		StockMovementType type,
		Long warehouseId,
		String warehouseName,
		Long variantId,
		String productName,
		String sku,
		String variantName,
		@Schema(description = "Số thay đổi của tồn: dương là tăng, âm là giảm", example = "-3")
		int quantity,
		@Schema(description = "Số đang có trong kho sau phiếu này", example = "7")
		int onHandAfter,
		String note,
		@Schema(description = "Phiếu bị đảo, nếu đây là phiếu đảo")
		Long reversalOfId,
		Long createdById,
		String createdByName,
		Instant createdAt) {
}
