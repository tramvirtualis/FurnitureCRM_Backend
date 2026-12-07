package com.mocan.crm.inventory;

/**
 * Loại phiếu trên thẻ kho. Khớp CHECK constraint {@code ck_stock_movements_type}.
 */
public enum StockMovementType {
	/** Nhập hàng vào kho */
	RECEIPT,
	/** Xuất kho thủ công (hư hỏng, trả nhà cung cấp, xuất mẫu...) */
	ISSUE,
	/** Kiểm kê: ghi phần chênh lệch giữa số đếm được và số trên hệ thống */
	ADJUSTMENT,
	/** Chuyển kho: phiếu xuất ở kho đi */
	TRANSFER_OUT,
	/** Chuyển kho: phiếu nhập ở kho đến */
	TRANSFER_IN,
	/** Phiếu đảo của một phiếu ghi nhầm */
	REVERSAL,
	/** Xuất kho khi giao đơn hàng (trừ cả hàng đã giữ cho đơn) */
	SALE;

	// Chuyển kho ghi nhầm thì chuyển ngược lại; phiếu đảo không đảo tiếp được;
	// phiếu bán theo đơn thì xử lý qua đơn (trả hàng), không đảo trên thẻ kho
	boolean isReversible() {
		return this == RECEIPT || this == ISSUE || this == ADJUSTMENT;
	}
}
