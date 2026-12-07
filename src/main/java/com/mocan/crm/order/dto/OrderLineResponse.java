package com.mocan.crm.order.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Một dòng hàng; SKU, tên, giá là bản chụp lúc lưu đơn.
 */
public record OrderLineResponse(
		Long id,
		Long variantId,
		Long warehouseId,
		String warehouseName,
		@Schema(example = "SF-ELBA-XAM")
		String sku,
		@Schema(example = "Sofa góc Elba")
		String productName,
		@Schema(example = "Xám, 2m4")
		String variantName,
		@Schema(example = "12500000")
		BigDecimal unitPrice,
		@Schema(example = "2")
		int quantity,
		@Schema(example = "500000")
		BigDecimal discount,
		@Schema(description = "unitPrice x quantity - discount", example = "24500000")
		BigDecimal lineTotal) {
}
