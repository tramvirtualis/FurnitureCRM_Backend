package com.mocan.crm.project.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.mocan.crm.project.ProjectStage;
import com.mocan.crm.project.ProjectType;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Chi tiết dự án kèm lịch sử chuyển giai đoạn và duyệt thiết kế, cũ trước.
 */
public record ProjectResponse(
		Long id,
		@Schema(example = "DA000012")
		String code,
		String name,
		Long customerId,
		String customerName,
		Long ownerId,
		String ownerName,
		Long storeId,
		String storeName,
		Long designerId,
		String designerName,
		ProjectType type,
		ProjectStage stage,
		Instant stageEnteredAt,
		String address,
		BigDecimal budget,
		LocalDate expectedHandoverDate,
		String description,
		String cancelReason,
		@Schema(description = "Hạn bảo hành, có từ lúc bàn giao thi công")
		LocalDate warrantyUntil,
		List<StageChangeResponse> history,
		@Schema(description = "Ba mốc duyệt thiết kế theo thứ tự 2D, 3D, hồ sơ kỹ thuật")
		List<DesignMilestoneResponse> milestones,
		@Schema(description = "Mọi lần duyệt, yêu cầu sửa các mốc thiết kế, cũ trước")
		List<MilestoneEventResponse> milestoneHistory,
		Long createdById,
		String createdByName,
		Instant createdAt,
		Instant updatedAt) {
}
