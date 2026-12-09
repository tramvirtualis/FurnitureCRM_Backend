package com.mocan.crm.project.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.mocan.crm.project.ProjectStage;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Chi tiết dự án kèm lịch sử chuyển giai đoạn, cũ trước.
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
		ProjectStage stage,
		Instant stageEnteredAt,
		String address,
		BigDecimal budget,
		LocalDate expectedHandoverDate,
		String description,
		String cancelReason,
		List<StageChangeResponse> history,
		Long createdById,
		String createdByName,
		Instant createdAt,
		Instant updatedAt) {
}
