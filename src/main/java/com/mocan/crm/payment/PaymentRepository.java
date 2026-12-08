package com.mocan.crm.payment;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface PaymentRepository extends JpaRepository<Payment, Long> {

	// Mọi phiếu của một chứng từ theo thứ tự nhập, kể cả phiếu đảo
	List<Payment> findBySourceTypeAndSourceIdOrderByIdAsc(PaymentSourceType sourceType, Long sourceId);

	Optional<Payment> findByCreatedByAndIdempotencyKey(Long createdBy, String idempotencyKey);

}
