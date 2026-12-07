package com.mocan.crm.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Giá trị biến thể đã chọn cho một thuộc tính.
 */
public record VariantOptionResponse(
		Long attributeId,
		@Schema(example = "Màu")
		String attributeName,
		Long valueId,
		@Schema(example = "Xám")
		String value) {
}
