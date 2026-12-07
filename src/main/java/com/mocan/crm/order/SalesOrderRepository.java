package com.mocan.crm.order;

import java.util.Collection;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

interface SalesOrderRepository extends JpaRepository<SalesOrder, Long>, JpaSpecificationExecutor<SalesOrder> {

	// Khóa đơn khi sửa hoặc chuyển trạng thái, để hai request không cùng xác nhận / giao / hủy một đơn
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<SalesOrder> findWithLockById(Long id);

	@Query("""
			SELECT CASE WHEN COUNT(l) > 0 THEN true ELSE false END
			FROM SalesOrderLine l
			WHERE l.variantId IN :variantIds AND l.order.status IN :statuses
			""")
	boolean hasLinesForVariants(Collection<Long> variantIds, Collection<OrderStatus> statuses);

}
