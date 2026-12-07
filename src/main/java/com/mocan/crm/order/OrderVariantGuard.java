package com.mocan.crm.order;

import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.mocan.crm.common.error.BusinessException;
import com.mocan.crm.product.ProductVariantsRemoving;

import lombok.RequiredArgsConstructor;

// Chạy đồng bộ trong transaction xóa biến thể; ném lỗi là chặn luôn việc xóa.
// Đơn đã giao hoặc đã hủy thì không cản (đơn giữ bản chụp SKU, tên, giá)
@Component
@RequiredArgsConstructor
class OrderVariantGuard {

	static final String VARIANT_IN_OPEN_ORDER = "VARIANT_IN_OPEN_ORDER";

	private final SalesOrderRepository orderRepository;

	@EventListener
	void onVariantsRemoving(ProductVariantsRemoving event) {
		if (!event.variantIds().isEmpty() && orderRepository.hasLinesForVariants(event.variantIds(),
				List.of(OrderStatus.DRAFT, OrderStatus.CONFIRMED))) {
			throw new BusinessException(HttpStatus.CONFLICT, VARIANT_IN_OPEN_ORDER,
					"Biến thể đang nằm trong đơn chưa giao. Hãy giao hoặc hủy các đơn đó trước khi xóa.");
		}
	}

}
