package com.mocan.crm.customer.dto;

import com.mocan.crm.customer.CustomerSource;
import com.mocan.crm.customer.CustomerStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Dùng cho cả tạo mới và cập nhật khách.
 */
public record CustomerRequest(
		@Schema(example = "Nguyễn Thị Lan")
		@NotBlank @Size(max = 150)
		String fullName,

		@Schema(description = "Số di động Việt Nam; chấp nhận dấu cách, dấu chấm, +84", example = "0912 345 678")
		@NotBlank @Size(max = 20)
		String phone,

		@Schema(example = "lan.nguyen@gmail.com")
		@Email @Size(max = 255)
		String email,

		@Schema(example = "12 Nguyễn Huệ, Quận 1, TP.HCM")
		@Size(max = 500)
		String address,

		@Schema(example = "FACEBOOK")
		@NotNull
		CustomerSource source,

		@Schema(description = "Bỏ trống khi tạo mới thì là LEAD; khi cập nhật thì giữ nguyên", example = "LEAD")
		CustomerStatus status,

		@Schema(description = "Sale phụ trách. Chỉ ADMIN, MANAGER được chọn; SALE tạo khách thì tự là người phụ trách",
				example = "3")
		Long ownerId) {
}
