package com.mocan.crm.project.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.mocan.crm.project.ProjectStage;
import com.mocan.crm.project.ProjectType;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Một dự án trong danh sách hoặc trên bảng kéo thả, không kèm lịch sử.
 */
public record ProjectSummaryResponse(
		Long id,
		@Schema(example = "DA000012")
		String code,
		String name,
		Long customerId,
		@Schema(description = "null nếu khách đã bị xóa")
		String customerName,
		Long ownerId,
		String ownerName,
		Long storeId,
		String storeName,
		Long designerId,
		String designerName,
		ProjectType type,
		ProjectStage stage,
		@Schema(description = "Lúc vào giai đoạn hiện tại")
		Instant stageEnteredAt,
		BigDecimal budget,
		LocalDate expectedHandoverDate,
		@Schema(description = "Hạn bảo hành, có từ lúc bàn giao thi công")
		LocalDate warrantyUntil,
		Instant updatedAt) {
}
