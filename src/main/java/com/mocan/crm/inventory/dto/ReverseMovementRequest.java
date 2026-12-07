package com.mocan.crm.inventory.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record ReverseMovementRequest(
		@Schema(description = "Lý do đảo phiếu", example = "Ghi nhầm số lượng")
		@Size(max = 500)
		String note) {
}
