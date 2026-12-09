package com.mocan.crm.project.dto;

import com.mocan.crm.project.ProjectStage;
import com.mocan.crm.project.ProjectType;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Tham số lọc và phân trang của danh sách dự án (query string).
 */
public record ProjectSearchRequest(
		@Schema(description = "Tìm theo tên dự án hoặc mã (DA000123)")
		@Size(max = 100)
		String q,

		ProjectStage stage,

		ProjectType type,

		Long customerId,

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
