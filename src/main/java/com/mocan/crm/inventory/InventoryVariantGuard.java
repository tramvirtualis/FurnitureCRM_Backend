package com.mocan.crm.inventory;

import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.mocan.crm.common.error.BusinessException;
import com.mocan.crm.product.ProductVariantsRemoving;

import lombok.RequiredArgsConstructor;

// Chạy đồng bộ trong transaction xóa biến thể; ném lỗi là chặn luôn việc xóa
@Component
@RequiredArgsConstructor
class InventoryVariantGuard {

	static final String VARIANT_HAS_STOCK = "VARIANT_HAS_STOCK";

	private final InventoryRepository inventoryRepository;

	@EventListener
	void onVariantsRemoving(ProductVariantsRemoving event) {
		if (!event.variantIds().isEmpty()
				&& inventoryRepository.existsByVariantIdInAndOnHandGreaterThan(event.variantIds(), 0)) {
			throw new BusinessException(HttpStatus.CONFLICT, VARIANT_HAS_STOCK,
					"Biến thể còn hàng trong kho. Hãy xuất hết hàng trước khi xóa.");
		}
	}

}
