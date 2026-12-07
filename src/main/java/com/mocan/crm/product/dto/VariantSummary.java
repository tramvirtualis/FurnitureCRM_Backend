package com.mocan.crm.product.dto;

/**
 * Thông tin gọn của một biến thể kèm tên sản phẩm, cho module khác hiển thị (tồn kho, đơn hàng, báo giá).
 */
public record VariantSummary(
		Long variantId,
		Long productId,
		String productName,
		String sku,
		String variantName) {
}
