package com.mocan.crm.customer.dto;

import com.mocan.crm.customer.CustomerSource;
import com.mocan.crm.customer.CustomerStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Tham số lọc và phân trang của danh sách khách (query string).
 */
public record CustomerSearchRequest(
		@Schema(description = "Tìm theo tên, email hoặc một phần số điện thoại", example = "lan")
		@Size(max = 100)
		String q,

		CustomerSource source,

		CustomerStatus status,

		@Schema(description = "Lọc theo sale phụ trách (SALE luôn chỉ thấy khách của mình)")
		Long ownerId,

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
