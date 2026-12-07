package com.mocan.crm.inventory.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Nhập kho hoặc xuất kho một biến thể. Xuất kho phải ghi lý do (nhóm kiểm tra {@link Issue}).
 */
public record StockMovementRequest(
		@NotNull
		Long warehouseId,

		@NotNull
		Long variantId,

		@Schema(description = "Số lượng, luôn dương", example = "10")
		@NotNull @Positive @Max(1_000_000)
		Integer quantity,

		@Schema(description = "Ghi chú; bắt buộc khi xuất kho", example = "Nhập lô tháng 12")
		@NotBlank(groups = Issue.class) @Size(max = 500)
		String note) {

	/** Nhóm kiểm tra riêng cho xuất kho */
	public interface Issue {
	}

}
