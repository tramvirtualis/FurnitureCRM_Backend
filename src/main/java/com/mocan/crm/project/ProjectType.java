package com.mocan.crm.project;

import static com.mocan.crm.project.ProjectStage.ACCEPTANCE;
import static com.mocan.crm.project.ProjectStage.CONTRACT;
import static com.mocan.crm.project.ProjectStage.DESIGN;
import static com.mocan.crm.project.ProjectStage.DESIGN_DELIVERED;
import static com.mocan.crm.project.ProjectStage.HANDOVER;
import static com.mocan.crm.project.ProjectStage.INSTALLATION;
import static com.mocan.crm.project.ProjectStage.PRODUCTION;
import static com.mocan.crm.project.ProjectStage.QUOTATION;
import static com.mocan.crm.project.ProjectStage.SURVEY;

import java.util.List;

/**
 * Loại dịch vụ của dự án, quyết định các giai đoạn dự án đi qua (không gồm hủy).
 */
public enum ProjectType {

	// Khách chỉ thuê thiết kế, tự thi công
	DESIGN_ONLY(List.of(SURVEY, DESIGN, DESIGN_DELIVERED)),
	DESIGN_AND_BUILD(List.of(SURVEY, DESIGN, QUOTATION, CONTRACT, PRODUCTION, INSTALLATION, ACCEPTANCE, HANDOVER));

	private final List<ProjectStage> pipeline;

	ProjectType(List<ProjectStage> pipeline) {
		this.pipeline = pipeline;
	}

	// Các giai đoạn theo thứ tự làm việc
	public List<ProjectStage> pipeline() {
		return pipeline;
	}

	// Đổi loại chỉ khi dự án đang ở giai đoạn chung của cả hai loại
	static boolean isShared(ProjectStage stage) {
		return stage == SURVEY || stage == DESIGN;
	}

	// Chỉ đi tới giai đoạn liền sau hoặc lùi về giai đoạn liền trước
	boolean isNext(ProjectStage from, ProjectStage to) {
		int index = pipeline.indexOf(from);
		return index >= 0 && pipeline.indexOf(to) == index + 1;
	}

	boolean isPrevious(ProjectStage from, ProjectStage to) {
		int index = pipeline.indexOf(from);
		return index > 0 && pipeline.indexOf(to) == index - 1;
	}

}
