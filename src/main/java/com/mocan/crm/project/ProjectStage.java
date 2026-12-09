package com.mocan.crm.project;

import java.util.Arrays;
import java.util.List;

/**
 * Giai đoạn của dự án theo đúng thứ tự làm việc. HANDOVER (bàn giao xong) và CANCELLED là trạng thái cuối.
 */
public enum ProjectStage {

	SURVEY,
	DESIGN,
	QUOTATION,
	CONTRACT,
	PRODUCTION,
	INSTALLATION,
	HANDOVER,
	CANCELLED;

	// Các giai đoạn đang chạy hoặc đã bàn giao, theo thứ tự; không gồm hủy
	public static final List<ProjectStage> PIPELINE = Arrays.stream(values()).filter(s -> s != CANCELLED).toList();

	public boolean isClosed() {
		return this == HANDOVER || this == CANCELLED;
	}

	// Chỉ đi tới giai đoạn liền sau hoặc lùi về giai đoạn liền trước
	boolean isNextOf(ProjectStage current) {
		return this != CANCELLED && ordinal() == current.ordinal() + 1;
	}

	boolean isPreviousOf(ProjectStage current) {
		return this != CANCELLED && ordinal() == current.ordinal() - 1;
	}

}
