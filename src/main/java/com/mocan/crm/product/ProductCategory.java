package com.mocan.crm.product;

/**
 * Loại sản phẩm. Khớp CHECK constraint {@code ck_products_category}; thêm loại mới cần migration.
 */
public enum ProductCategory {
	SOFA,
	/** Bàn ăn, bàn trà, bàn làm việc */
	TABLE,
	CHAIR,
	BED,
	/** Tủ quần áo */
	WARDROBE,
	/** Tủ bếp, tủ giày, kệ tivi */
	CABINET,
	/** Kệ sách, kệ trang trí */
	SHELF,
	/** Đèn, thảm, tranh, phụ kiện */
	DECOR,
	OTHER
}
