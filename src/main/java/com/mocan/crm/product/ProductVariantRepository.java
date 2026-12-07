package com.mocan.crm.product;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

// Mọi truy vấn chỉ xét biến thể chưa xóa (entity có @SQLRestriction)
interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {

	List<ProductVariant> findByProductIdOrderByIdAsc(Long productId);

	Optional<ProductVariant> findByIdAndProductId(Long id, Long productId);

	List<ProductVariant> findBySkuIn(Collection<String> skus);

	boolean existsBySku(String sku);

	boolean existsBySkuAndIdNot(String sku, Long id);

	long countByProductId(Long productId);

	// Biến thể còn bán có SKU hoặc tên sản phẩm chứa từ khóa (đã escape, kèm %)
	@Query("""
			SELECT v.id FROM ProductVariant v, Product p
			WHERE p.id = v.productId
			AND (v.sku LIKE :skuText ESCAPE '\\' OR LOWER(p.name) LIKE :nameText ESCAPE '\\')
			""")
	List<Long> findIdsByKeyword(String skuText, String nameText);

	// Số biến thể và khoảng giá của mỗi sản phẩm trong một trang danh sách, gộp một câu để tránh N+1
	@Query("""
			SELECT v.productId AS productId, COUNT(v) AS variantCount, MIN(v.price) AS minPrice, MAX(v.price) AS maxPrice
			FROM ProductVariant v
			WHERE v.productId IN :productIds
			GROUP BY v.productId
			""")
	List<VariantStats> statsByProductIds(Collection<Long> productIds);

	interface VariantStats {

		Long getProductId();

		long getVariantCount();

		BigDecimal getMinPrice();

		BigDecimal getMaxPrice();

	}

}
