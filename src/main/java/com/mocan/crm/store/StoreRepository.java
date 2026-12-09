package com.mocan.crm.store;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface StoreRepository extends JpaRepository<Store, Long>, JpaSpecificationExecutor<Store> {

	boolean existsByCode(String code);

	boolean existsByCodeAndIdNot(String code, Long id);

}
