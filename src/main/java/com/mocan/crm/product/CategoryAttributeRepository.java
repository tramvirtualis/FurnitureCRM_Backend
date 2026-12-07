package com.mocan.crm.product;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface CategoryAttributeRepository extends JpaRepository<CategoryAttribute, Long> {

	List<CategoryAttribute> findByCategoryOrderByPositionAsc(ProductCategory category);

	List<CategoryAttribute> findAllByOrderByCategoryAscPositionAsc();

	List<CategoryAttribute> findByAttributeId(Long attributeId);

	// Chạy ngay (không đợi flush) để bộ mới insert sau không đụng unique (category, attribute_id)
	@Modifying(flushAutomatically = true)
	@Query("DELETE FROM CategoryAttribute c WHERE c.category = :category")
	void deleteByCategory(ProductCategory category);

}
