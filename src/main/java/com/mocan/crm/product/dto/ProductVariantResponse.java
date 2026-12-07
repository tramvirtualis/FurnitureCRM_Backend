package com.mocan.crm.product.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

public record ProductVariantResponse(
		Long id,
		@Schema(example = "SF-ELBA-XAM-24")
		String sku,
		@Schema(description = "Ghép từ các giá trị thuộc tính theo thứ tự của bộ, hoặc tên gõ tự do", example = "Xám, 2m4")
		String name,
		@Schema(example = "12500000")
		BigDecimal price,
		@Schema(description = "Theo thứ tự thuộc tính trong bộ của loại sản phẩm; rỗng khi tên gõ tự do")
		List<VariantOptionResponse> options,
		Instant createdAt,
		Instant updatedAt) {
}
