package com.mocan.crm.order;

/**
 * Trạng thái đơn bán lẻ. Khớp CHECK constraint {@code ck_orders_status}.
 */
public enum OrderStatus {
	/** Đang soạn, sửa được, chưa giữ hàng */
	DRAFT,
	/** Đã chốt với khách, đã giữ hàng ở kho */
	CONFIRMED,
	/** Đã giao, đã xuất kho */
	DELIVERED,
	/** Đã hủy; nếu đã giữ hàng thì đã trả lại */
	CANCELLED
}
