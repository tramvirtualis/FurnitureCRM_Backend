package com.mocan.crm.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Thêm hoặc sửa một giá trị thuộc tính. Đổi tên giá trị thì tên các biến thể đang dùng được ghép lại.
 */
public record AttributeValueRequest(
		@Schema(example = "Xám tro")
		@NotBlank @Size(max = 60)
		String value,

		@Schema(description = "false: ngừng dùng cho biến thể mới; bỏ trống khi thêm là đang dùng, khi sửa là giữ nguyên")
		Boolean active) {
}
