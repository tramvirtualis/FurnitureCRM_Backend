package com.mocan.crm.project;

/**
 * Giai đoạn của dự án. Thứ tự đi qua các giai đoạn tùy loại dự án ({@link ProjectType#pipeline()}).
 * Bàn giao hồ sơ thiết kế, bàn giao thi công và hủy là trạng thái cuối.
 */
public enum ProjectStage {

	SURVEY,
	DESIGN,
	// Dự án chỉ thiết kế: đã bàn giao hồ sơ thiết kế cho khách
	DESIGN_DELIVERED,
	QUOTATION,
	CONTRACT,
	PRODUCTION,
	INSTALLATION,
	// Khách nghiệm thu; còn hạng mục phải sửa thì lùi về lắp đặt
	ACCEPTANCE,
	HANDOVER,
	CANCELLED;

	public boolean isClosed() {
		return this == DESIGN_DELIVERED || this == HANDOVER || this == CANCELLED;
	}

}
