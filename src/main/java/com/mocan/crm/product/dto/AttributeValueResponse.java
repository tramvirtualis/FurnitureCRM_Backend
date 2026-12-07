package com.mocan.crm.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record AttributeValueResponse(
		Long id,
		@Schema(example = "Xám")
		String value,
		@Schema(description = "false: đã ngừng dùng, biến thể mới không chọn được")
		boolean active) {
}
