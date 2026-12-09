package com.mocan.crm.project.dto;

import java.time.Instant;

import com.mocan.crm.project.DesignMilestone;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Trạng thái một mốc thiết kế, tính từ nhật ký duyệt.
 */
public record DesignMilestoneResponse(
		DesignMilestone milestone,
		@Schema(description = "Lần ghi gần nhất là khách duyệt")
		boolean approved,
		@Schema(description = "Số lần khách yêu cầu sửa", example = "2")
		int revisionCount,
		@Schema(description = "Lúc duyệt, null khi chưa duyệt")
		Instant approvedAt,
		Long approvedById,
		String approvedByName) {
}
