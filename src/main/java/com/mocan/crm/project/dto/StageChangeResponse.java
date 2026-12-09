package com.mocan.crm.project.dto;

import java.time.Instant;

import com.mocan.crm.project.ProjectStage;

import io.swagger.v3.oas.annotations.media.Schema;

public record StageChangeResponse(
		@Schema(description = "null: lúc tạo dự án")
		ProjectStage fromStage,
		ProjectStage toStage,
		String note,
		Long changedById,
		String changedByName,
		Instant changedAt) {
}
