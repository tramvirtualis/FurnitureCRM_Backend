package com.mocan.crm.payment;

/**
 * Hình thức thanh toán. Khớp CHECK constraint {@code ck_payments_method}.
 */
public enum PaymentMethod {
	CASH,
	BANK_TRANSFER,
	CARD
}
