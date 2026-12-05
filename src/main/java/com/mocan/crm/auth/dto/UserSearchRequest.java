package com.mocan.crm.auth.dto;

import com.mocan.crm.auth.Role;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Tham số lọc và phân trang của danh sách nhân viên (query string).
 */
public record UserSearchRequest(
		@Schema(description = "Tìm theo tên hoặc email", example = "lan")
		@Size(max = 100)
		String q,

		Role role,

		Long teamId,

		@Schema(description = "true: đang hoạt động, false: đã khóa, bỏ trống: tất cả")
		Boolean active,

		@Schema(description = "Trang, bắt đầu từ 0", defaultValue = "0")
		@Min(0)
		Integer page,

		@Schema(description = "Số dòng mỗi trang, tối đa 100", defaultValue = "20")
		@Min(1) @Max(100)
		Integer size) {

	public int pageOrDefault() {
		return page == null ? 0 : page;
	}

	public int sizeOrDefault() {
		return size == null ? 20 : size;
	}

}
