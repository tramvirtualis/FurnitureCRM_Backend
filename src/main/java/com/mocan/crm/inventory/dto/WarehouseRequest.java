package com.mocan.crm.inventory.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Dùng cho cả thêm và sửa kho.
 */
public record WarehouseRequest(
		@Schema(description = "Mã kho, duy nhất; tự chuyển về chữ in hoa", example = "Q1")
		@NotBlank @Size(max = 30)
		@Pattern(regexp = "\\s*[A-Za-z0-9][A-Za-z0-9._-]*\\s*", message = "Mã kho chỉ gồm chữ không dấu, số và . _ -")
		String code,

		@Schema(example = "Showroom Quận 1")
		@NotBlank @Size(max = 150)
		String name,

		@Schema(example = "12 Nguyễn Huệ, Quận 1, TP.HCM")
		@Size(max = 500)
		String address,

		@Schema(description = "Chi nhánh của kho, phải đang hoạt động; để trống với kho tổng", example = "1")
		Long storeId) {
}
