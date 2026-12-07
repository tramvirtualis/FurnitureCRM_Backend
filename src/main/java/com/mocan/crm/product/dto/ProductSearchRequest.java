package com.mocan.crm.product.dto;

import com.mocan.crm.product.ProductCategory;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Tham số lọc và phân trang của danh mục sản phẩm (query string).
 */
public record ProductSearchRequest(
		@Schema(description = "Tìm theo tên sản phẩm hoặc một phần SKU", example = "elba")
		@Size(max = 100)
		String q,

		ProductCategory category,

		@Schema(description = "Trang, bắt đầu từ 0", defaultValue = "0")
		@Min(0)
		Integer page,

		@Schema(description = "Số dòng mỗi trang, tối đa 100", defaultValue = "20")
		@Min(1) @Max(100)
		Integer size) {

	public static final int DEFAULT_SIZE = 20;

	public int pageOrDefault() {
		return page == null ? 0 : page;
	}

	public int sizeOrDefault() {
		return size == null ? DEFAULT_SIZE : size;
	}

}
