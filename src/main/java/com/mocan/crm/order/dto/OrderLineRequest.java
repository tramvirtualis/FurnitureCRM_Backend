package com.mocan.crm.order.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Một dòng hàng. Giá lấy từ biến thể lúc lưu đơn, không nhận từ client.
 */
public record OrderLineRequest(
		@NotNull
		Long variantId,

		@Schema(description = "Kho xuất hàng của dòng này")
		@NotNull
		Long warehouseId,

		@Schema(example = "2")
		@NotNull @Positive @Max(10_000)
		Integer quantity,

		@Schema(description = "Giảm giá cho cả dòng (VND), bỏ trống là 0", example = "500000")
		@PositiveOrZero @Digits(integer = 15, fraction = 0)
		BigDecimal discount) {
}
