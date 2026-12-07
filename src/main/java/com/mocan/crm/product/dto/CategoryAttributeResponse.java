package com.mocan.crm.product.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Một thuộc tính trong bộ, kèm mọi giá trị (frontend ẩn giá trị đã ngừng dùng khi thêm biến thể).
 */
public record CategoryAttributeResponse(
		Long attributeId,
		@Schema(example = "Màu")
		String name,
		boolean required,
		List<AttributeValueResponse> values) {
}
