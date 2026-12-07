package com.mocan.crm.product.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Thêm hoặc đổi tên thuộc tính. {@code values} chỉ dùng khi thêm; sau đó giá trị sửa qua /values.
 */
public record ProductAttributeRequest(
		@Schema(example = "Chất liệu bọc")
		@NotBlank @Size(max = 60)
		String name,

		@Schema(description = "Giá trị ban đầu theo thứ tự hiện trong ô chọn", example = "[\"Vải bố\", \"Da PU\"]")
		@Size(max = 100)
		List<@NotBlank @Size(max = 60) String> values) {
}
