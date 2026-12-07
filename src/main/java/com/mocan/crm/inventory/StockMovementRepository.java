package com.mocan.crm.inventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface StockMovementRepository
		extends JpaRepository<StockMovement, Long>, JpaSpecificationExecutor<StockMovement> {

	boolean existsByReversalOfId(Long reversalOfId);

}
