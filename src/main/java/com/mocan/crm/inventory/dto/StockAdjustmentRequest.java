package com.mocan.crm.inventory.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Kiểm kê: đặt số đang có về đúng số đếm được; thẻ kho ghi phần chênh lệch.
 */
public record StockAdjustmentRequest(
		@NotNull
		Long warehouseId,

		@NotNull
		Long variantId,

		@Schema(description = "Số đếm được thực tế", example = "8")
		@NotNull @PositiveOrZero @Max(1_000_000)
		Integer countedQuantity,

		@Schema(example = "Kiểm kê cuối tháng 12")
		@NotBlank @Size(max = 500)
		String note) {
}
