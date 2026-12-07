package com.mocan.crm.product.dto;

import java.util.List;

import com.mocan.crm.product.ProductCategory;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Thêm sản phẩm kèm các biến thể. Sản phẩm luôn có ít nhất một biến thể để bán được.
 */
public record CreateProductRequest(
		@Schema(example = "Sofa góc Elba")
		@NotBlank @Size(max = 200)
		String name,

		@Schema(example = "SOFA")
		@NotNull
		ProductCategory category,

		@Schema(example = "Khung gỗ sồi, đệm mút D40, vải bố chống thấm")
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
		Integer warrantyMonths,

		@NotEmpty @Size(max = 50)
		List<@Valid @NotNull ProductVariantRequest> variants) {
}
