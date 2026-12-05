package com.mocan.crm.customer;

/**
 * Trạng thái chăm sóc khách. Khớp CHECK constraint {@code ck_customers_status}.
 * Tiến độ từng dự án nằm ở giai đoạn (stage) của dự án, không nằm ở đây.
 */
public enum CustomerStatus {
	/** Khách tiềm năng, chưa mua hay ký hợp đồng */
	LEAD,
	/** Đã mua hàng hoặc ký hợp đồng */
	CUSTOMER,
	/** Ngừng chăm sóc */
	INACTIVE
}
