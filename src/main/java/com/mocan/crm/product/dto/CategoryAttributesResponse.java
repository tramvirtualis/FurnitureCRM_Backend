package com.mocan.crm.product.dto;

import java.util.List;

import com.mocan.crm.product.ProductCategory;

/**
 * Bộ thuộc tính của một loại sản phẩm, đủ để dựng form biến thể.
 */
public record CategoryAttributesResponse(
		ProductCategory category,
		List<CategoryAttributeResponse> attributes) {
}
