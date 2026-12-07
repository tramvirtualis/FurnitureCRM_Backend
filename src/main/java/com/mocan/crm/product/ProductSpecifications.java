package com.mocan.crm.product;

import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

/**
 * Điều kiện lọc danh mục sản phẩm. Điều kiện nào null thì bỏ qua.
 */
final class ProductSpecifications {

	private ProductSpecifications() {
	}

	// Tìm theo tên sản phẩm (không phân biệt hoa thường) hoặc một phần SKU của biến thể còn bán
	static Specification<Product> matchesKeyword(String keyword) {
		if (keyword == null || keyword.isBlank()) {
			return null;
		}
		String escaped = escapeLike(keyword.trim());
		String byNameText = "%" + escaped.toLowerCase(Locale.ROOT) + "%";
		String bySkuText = "%" + escaped.toUpperCase(Locale.ROOT) + "%";
		return (root, query, cb) -> {
			var variant = query.subquery(Long.class);
			var v = variant.from(ProductVariant.class);
			variant.select(v.get("id"))
					.where(cb.equal(v.get("productId"), root.get("id")), cb.like(v.get("sku"), bySkuText, '\\'));
			return cb.or(cb.like(cb.lower(root.get("name")), byNameText, '\\'), cb.exists(variant));
		};
	}

	static Specification<Product> inCategory(ProductCategory category) {
		return category == null ? null : (root, query, cb) -> cb.equal(root.get("category"), category);
	}

	private static String escapeLike(String value) {
		return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

}
