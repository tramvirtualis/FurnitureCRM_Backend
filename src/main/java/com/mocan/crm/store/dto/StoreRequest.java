package com.mocan.crm.store.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Dùng cho cả thêm và sửa chi nhánh.
 */
public record StoreRequest(
		@Schema(description = "Mã chi nhánh, duy nhất; tự chuyển về chữ in hoa", example = "HCM-Q7")
		@NotBlank @Size(max = 30)
		@Pattern(regexp = "\\s*[A-Za-z0-9][A-Za-z0-9._-]*\\s*", message = "Mã chi nhánh chỉ gồm chữ không dấu, số và . _ -")
		String code,

		@Schema(example = "Showroom Quận 7")
		@NotBlank @Size(max = 150)
		String name,

		@Schema(example = "101 Tôn Dật Tiên, Quận 7, TP.HCM")
		@Size(max = 500)
		String address,

		@Schema(example = "028 3456 7890")
		@Size(max = 20)
		@Pattern(regexp = "\\s*(\\+?[0-9][0-9 .-]*)?\\s*", message = "Số điện thoại chỉ gồm số, khoảng trắng, dấu chấm và gạch ngang")
		String phone,

		@Schema(example = "8:30 - 21:00, thứ Hai đến Chủ nhật")
		@Size(max = 200)
		String openingHours) {
}
