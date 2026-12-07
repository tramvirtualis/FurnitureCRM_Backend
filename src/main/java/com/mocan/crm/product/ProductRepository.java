package com.mocan.crm.product;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;

interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

	// Khóa dòng sản phẩm khi xóa biến thể, để hai request không cùng xóa hai biến thể cuối cùng
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Product> findWithLockById(Long id);

}
