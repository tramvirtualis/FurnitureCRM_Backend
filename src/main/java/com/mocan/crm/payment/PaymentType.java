package com.mocan.crm.payment;

/**
 * Loại phiếu. Khớp CHECK constraint {@code ck_payments_type}.
 */
public enum PaymentType {
	/** Khách trả tiền: làm tăng số đã thu */
	RECEIPT,
	/** Trả lại tiền cho khách: làm giảm số đã thu */
	REFUND,
	/** Đảo một phiếu ghi sai; chỉ tạo qua API hủy phiếu, không nhận từ request ghi phiếu */
	VOID
}
