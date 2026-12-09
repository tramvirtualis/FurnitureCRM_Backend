package com.mocan.crm.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelProjectRequest(
		@Schema(example = "Khách chọn đơn vị khác")
		@NotBlank @Size(max = 500)
		String reason) {
}
