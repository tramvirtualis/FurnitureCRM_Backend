package com.mocan.crm.order.dto;

import com.mocan.crm.order.OrderStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Tham số lọc và phân trang của danh sách đơn (query string).
 */
public record OrderSearchRequest(
		OrderStatus status,

		Long customerId,

		@Schema(description = "Lọc theo sale phụ trách (SALE luôn chỉ thấy đơn của mình)")
		Long ownerId,

		@Schema(description = "Lọc theo chi nhánh")
		Long storeId,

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
