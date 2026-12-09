package com.mocan.crm.project.dto;

import java.util.List;

import com.mocan.crm.project.ProjectStage;
import com.mocan.crm.project.ProjectType;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Bảng kéo thả của một loại dự án: mỗi giai đoạn (trừ hủy) một cột, theo thứ tự làm việc.
 */
public record ProjectBoardResponse(
		ProjectType type,
		List<Column> columns,
		@Schema(description = "Số dự án đã hủy trong phạm vi người xem")
		long cancelledCount) {

	public record Column(
			ProjectStage stage,
			long count,
			@Schema(description = "Tối đa 20 dự án, nằm ở giai đoạn này lâu nhất trước")
			List<ProjectSummaryResponse> projects) {
	}

}
