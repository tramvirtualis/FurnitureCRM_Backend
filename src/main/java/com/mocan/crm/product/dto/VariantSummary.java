package com.mocan.crm.product.dto;

import java.math.BigDecimal;

/**
 * Thông tin gọn của một biến thể kèm tên sản phẩm, cho module khác hiển thị và chụp giá (tồn kho, đơn hàng, báo giá).
 */
public record VariantSummary(
		Long variantId,
		Long productId,
		String productName,
		String sku,
		String variantName,
		BigDecimal price) {
}
