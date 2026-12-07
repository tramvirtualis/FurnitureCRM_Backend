package com.mocan.crm.product.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Dùng cho cả thêm và sửa biến thể.
 */
public record ProductVariantRequest(
		@Schema(description = "Mã hàng, duy nhất trong các biến thể còn bán; tự chuyển về chữ in hoa",
				example = "SF-ELBA-XAM-24")
		@NotBlank @Size(max = 50)
		@Pattern(regexp = "\\s*[A-Za-z0-9][A-Za-z0-9._-]*\\s*", message = "SKU chỉ gồm chữ không dấu, số và . _ -")
		String sku,

		@Schema(example = "Xám, dài 2m4")
		@NotBlank @Size(max = 150)
		String name,

		@Schema(description = "Giá bán (VND, không có số lẻ)", example = "12500000")
		@NotNull @PositiveOrZero @Digits(integer = 15, fraction = 0)
		BigDecimal price) {
}
