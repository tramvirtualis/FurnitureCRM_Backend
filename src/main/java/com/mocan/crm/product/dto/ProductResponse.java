package com.mocan.crm.product.dto;

import java.time.Instant;
import java.util.List;

import com.mocan.crm.product.ProductCategory;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Chi tiết sản phẩm kèm thông số và các biến thể còn bán, theo thứ tự thêm vào.
 */
public record ProductResponse(
		Long id,
		@Schema(example = "Sofa góc Elba")
		String name,
		ProductCategory category,
		@Schema(description = "Đường dẫn ảnh chính (tương đối với gốc backend), null là chưa có ảnh",
				example = "/api/v1/product-images/3f2b8c1e-6a4d-4e7b-9c0a-1d2e3f4a5b6c.jpg")
		String imageUrl,
		String description,
		@Schema(description = "Chiều rộng (cm)", example = "240")
		Integer widthCm,
		@Schema(description = "Chiều sâu (cm)", example = "160")
		Integer depthCm,
		@Schema(description = "Chiều cao (cm)", example = "85")
		Integer heightCm,
		@Schema(example = "Khung gỗ dầu, nệm mút D40")
		String material,
		@Schema(description = "Bảo hành (tháng)", example = "24")
		Integer warrantyMonths,
		List<ProductVariantResponse> variants,
		Instant createdAt,
		Instant updatedAt) {
}
