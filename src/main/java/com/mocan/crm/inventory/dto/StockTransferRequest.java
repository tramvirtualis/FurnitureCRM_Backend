package com.mocan.crm.inventory.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Chuyển hàng giữa hai kho; ghi một phiếu xuất ở kho đi và một phiếu nhập ở kho đến.
 */
public record StockTransferRequest(
		@NotNull
		Long fromWarehouseId,

		@NotNull
		Long toWarehouseId,

		@NotNull
		Long variantId,

		@Schema(example = "2")
		@NotNull @Positive @Max(1_000_000)
		Integer quantity,

		@Schema(example = "Bổ sung hàng trưng bày")
		@Size(max = 500)
		String note) {
}
