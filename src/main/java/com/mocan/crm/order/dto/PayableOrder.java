package com.mocan.crm.order.dto;

import java.math.BigDecimal;

import com.mocan.crm.order.OrderStatus;

/**
 * Thông tin đơn mà module thanh toán cần: trạng thái quyết định có thu được không, tổng tiền là mức thu tối đa.
 */
public record PayableOrder(
		Long id,
		String code,
		OrderStatus status,
		BigDecimal total) {
}
