package com.mocan.crm.product;

import java.math.BigDecimal;
import java.util.List;

import org.mapstruct.Mapper;

import com.mocan.crm.product.dto.ProductResponse;
import com.mocan.crm.product.dto.ProductSummaryResponse;
import com.mocan.crm.product.dto.ProductVariantResponse;

@Mapper
interface ProductMapper {

	ProductVariantResponse toResponse(ProductVariant variant);

	ProductResponse toResponse(Product product, List<ProductVariantResponse> variants);

	ProductSummaryResponse toSummary(Product product, long variantCount, BigDecimal minPrice, BigDecimal maxPrice);

}
