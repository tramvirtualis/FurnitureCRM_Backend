package com.mocan.crm.product.dto;

import java.math.BigDecimal;
import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

public record ProductVariantResponse(
		Long id,
		@Schema(example = "SF-ELBA-XAM-24")
		String sku,
		@Schema(example = "Xám, dài 2m4")
		String name,
		@Schema(example = "12500000")
		BigDecimal price,
		Instant createdAt,
		Instant updatedAt) {
}
