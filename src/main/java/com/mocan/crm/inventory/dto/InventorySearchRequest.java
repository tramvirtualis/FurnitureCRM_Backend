package com.mocan.crm.inventory.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Tham số lọc và phân trang của danh sách tồn kho (query string).
 */
public record InventorySearchRequest(
		Long warehouseId,

		@Schema(description = "Xem tồn của một biến thể ở mọi kho")
		Long variantId,

		@Schema(description = "Tìm theo tên sản phẩm hoặc một phần SKU", example = "elba")
		@Size(max = 100)
		String q,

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
