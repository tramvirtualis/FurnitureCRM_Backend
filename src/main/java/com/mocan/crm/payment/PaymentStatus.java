package com.mocan.crm.payment;

/**
 * Tình trạng thu tiền của một chứng từ, tính từ các phiếu (không lưu trong DB).
 */
public enum PaymentStatus {
	UNPAID,
	/** Đã thu một phần, ví dụ tiền cọc */
	PARTIALLY_PAID,
	PAID,
	/** Đơn đã hủy mà còn tiền của khách chưa hoàn */
	REFUND_DUE
}
