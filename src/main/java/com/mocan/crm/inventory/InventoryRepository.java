package com.mocan.crm.inventory;

import java.util.Collection;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

// Chỉ đọc; ghi qua InventoryLedger
interface InventoryRepository extends JpaRepository<Inventory, Long>, JpaSpecificationExecutor<Inventory> {

	boolean existsByWarehouseIdAndVariantId(Long warehouseId, Long variantId);

	// reserved luôn <= on_hand nên kiểm on_hand là đủ
	boolean existsByWarehouseIdAndOnHandGreaterThan(Long warehouseId, int onHand);

	boolean existsByVariantIdInAndOnHandGreaterThan(Collection<Long> variantIds, int onHand);

}
