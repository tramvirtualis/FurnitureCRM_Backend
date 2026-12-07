package com.mocan.crm.product.dto;

import com.mocan.crm.product.ProductCategory;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Sửa thông tin chung và thông số của sản phẩm. Biến thể thêm / sửa / xóa qua /products/{id}/variants.
 * Đổi loại chỉ được khi mọi biến thể khớp bộ thuộc tính của loại mới.
 */
public record UpdateProductRequest(
		@Schema(example = "Sofa góc Elba")
		@NotBlank @Size(max = 200)
		String name,

		@Schema(example = "SOFA")
		@NotNull
		ProductCategory category,

		@Size(max = 2000)
		String description,

		@Schema(description = "Chiều rộng (cm)", example = "240")
		@Positive @Max(10_000)
		Integer widthCm,

		@Schema(description = "Chiều sâu (cm)", example = "160")
		@Positive @Max(10_000)
		Integer depthCm,

		@Schema(description = "Chiều cao (cm)", example = "85")
		@Positive @Max(10_000)
		Integer heightCm,

		@Schema(description = "Chất liệu chính", example = "Khung gỗ dầu, nệm mút D40")
		@Size(max = 200)
		String material,

		@Schema(description = "Bảo hành (tháng)", example = "24")
		@PositiveOrZero @Max(600)
		Integer warrantyMonths) {
}
