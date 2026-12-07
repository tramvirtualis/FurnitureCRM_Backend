package com.mocan.crm.product.dto;

import java.time.Instant;
import java.util.List;

import com.mocan.crm.product.ProductCategory;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Chi tiết sản phẩm kèm các biến thể còn bán, theo thứ tự thêm vào.
 */
public record ProductResponse(
		Long id,
		@Schema(example = "Sofa góc Elba")
		String name,
		ProductCategory category,
		String description,
		List<ProductVariantResponse> variants,
		Instant createdAt,
		Instant updatedAt) {
}
