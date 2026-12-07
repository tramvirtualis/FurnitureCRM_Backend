package com.mocan.crm.product.dto;

import java.time.Instant;
import java.util.List;

import com.mocan.crm.product.ProductCategory;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Thuộc tính kèm mọi giá trị (cả giá trị đã ngừng dùng) theo thứ tự hiện trong ô chọn.
 */
public record ProductAttributeResponse(
		Long id,
		@Schema(example = "Màu")
		String name,
		List<AttributeValueResponse> values,
		@Schema(description = "Các loại sản phẩm có thuộc tính này trong bộ")
		List<ProductCategory> categories,
		Instant createdAt,
		Instant updatedAt) {
}
