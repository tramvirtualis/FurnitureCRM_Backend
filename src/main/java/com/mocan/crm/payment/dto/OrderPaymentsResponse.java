package com.mocan.crm.payment.dto;

import java.math.BigDecimal;
import java.util.List;

import com.mocan.crm.order.OrderStatus;
import com.mocan.crm.payment.PaymentStatus;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Tình hình thu tiền của một đơn kèm các phiếu theo thứ tự nhập. Mọi số tiền do backend tính.
 */
public record OrderPaymentsResponse(
		Long orderId,
		@Schema(example = "DH000123")
		String orderCode,
		OrderStatus orderStatus,
		@Schema(description = "Tổng tiền đơn", example = "27500000")
		BigDecimal total,
		@Schema(description = "Đã thu trừ đã hoàn, không tính phiếu đã hủy", example = "10000000")
		BigDecimal paid,
		@Schema(description = "Còn phải thu; đơn đã hủy thì là 0", example = "17500000")
		BigDecimal remaining,
		PaymentStatus status,
		List<PaymentResponse> payments) {
}
