package com.mocan.crm.customer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface CustomerRepository extends JpaRepository<Customer, Long>, JpaSpecificationExecutor<Customer> {

	// Chỉ xét khách chưa xóa (entity có @SQLRestriction)
	boolean existsByPhone(String phone);

	boolean existsByPhoneAndIdNot(String phone, Long id);

}
