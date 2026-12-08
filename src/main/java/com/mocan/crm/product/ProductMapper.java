package com.mocan.crm.product;

import java.math.BigDecimal;
import java.util.List;

import org.mapstruct.Mapper;

import com.mocan.crm.product.dto.ProductResponse;
import com.mocan.crm.product.dto.ProductSummaryResponse;
import com.mocan.crm.product.dto.ProductVariantResponse;

// Biến thể kèm giá trị thuộc tính được dựng trong ProductService (cần bộ thuộc tính của loại);
// imageUrl dựng từ khóa ảnh qua ProductImageService.urlOf
@Mapper
interface ProductMapper {

	ProductResponse toResponse(Product product, String imageUrl, List<ProductVariantResponse> variants);

	ProductSummaryResponse toSummary(Product product, String imageUrl, long variantCount, BigDecimal minPrice, BigDecimal maxPrice);

}
