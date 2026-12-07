package com.mocan.crm.product;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

interface ProductAttributeRepository extends JpaRepository<ProductAttribute, Long> {

	List<ProductAttribute> findAllByOrderByNameAscIdAsc();

	boolean existsByNameIgnoreCase(String name);

	boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

}
