package com.mocan.crm.product;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface AttributeValueRepository extends JpaRepository<AttributeValue, Long> {

	List<AttributeValue> findByAttributeIdInOrderByPositionAscIdAsc(Collection<Long> attributeIds);

	Optional<AttributeValue> findByIdAndAttributeId(Long id, Long attributeId);

	boolean existsByAttributeIdAndValueIgnoreCase(Long attributeId, String value);

	boolean existsByAttributeIdAndValueIgnoreCaseAndIdNot(Long attributeId, String value, Long id);

	@Query("SELECT COALESCE(MAX(v.position), 0) FROM AttributeValue v WHERE v.attributeId = :attributeId")
	int maxPosition(Long attributeId);

	// Tính cả biến thể đã xóa mềm: khóa ngoại vẫn trỏ tới giá trị
	@Query(value = "SELECT EXISTS (SELECT 1 FROM product_variant_options WHERE value_id = :valueId)", nativeQuery = true)
	boolean isUsed(Long valueId);

	@Query(value = "SELECT EXISTS (SELECT 1 FROM product_variant_options WHERE attribute_id = :attributeId)",
			nativeQuery = true)
	boolean isAttributeUsed(Long attributeId);

	@Modifying
	@Query("DELETE FROM AttributeValue v WHERE v.attributeId = :attributeId")
	void deleteByAttributeId(Long attributeId);

}
