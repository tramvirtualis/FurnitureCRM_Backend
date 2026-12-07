package com.mocan.crm.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelOrderRequest(
		@Schema(example = "Khách đổi ý")
		@NotBlank @Size(max = 500)
		String reason) {
}
