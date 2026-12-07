package com.mocan.crm.product.dto;

import com.mocan.crm.product.ProductCategory;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Sửa thông tin chung của sản phẩm. Biến thể thêm / sửa / xóa qua /products/{id}/variants.
 */
public record UpdateProductRequest(
		@Schema(example = "Sofa góc Elba")
		@NotBlank @Size(max = 200)
		String name,

		@Schema(example = "SOFA")
		@NotNull
		ProductCategory category,

		@Size(max = 2000)
		String description) {
}
