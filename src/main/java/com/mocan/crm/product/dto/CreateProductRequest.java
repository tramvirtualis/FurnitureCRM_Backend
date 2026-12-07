package com.mocan.crm.product.dto;

import java.util.List;

import com.mocan.crm.product.ProductCategory;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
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

		@NotEmpty @Size(max = 50)
		List<@Valid @NotNull ProductVariantRequest> variants) {
}
