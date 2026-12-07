package com.mocan.crm.product.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.mocan.crm.product.ProductCategory;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Một dòng trong danh mục sản phẩm: không kèm biến thể, chỉ có số biến thể và khoảng giá.
 */
public record ProductSummaryResponse(
		Long id,
		@Schema(example = "Sofa góc Elba")
		String name,
		ProductCategory category,
		@Schema(example = "3")
		long variantCount,
		@Schema(description = "Giá thấp nhất trong các biến thể", example = "11000000")
		BigDecimal minPrice,
		@Schema(description = "Giá cao nhất trong các biến thể", example = "14500000")
		BigDecimal maxPrice,
		Instant createdAt,
		Instant updatedAt) {
}
