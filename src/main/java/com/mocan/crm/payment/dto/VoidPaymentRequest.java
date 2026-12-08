package com.mocan.crm.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Hủy một phiếu ghi sai. Phiếu gốc vẫn được giữ, kèm một phiếu đảo ghi lý do.
 */
public record VoidPaymentRequest(
		@Schema(example = "Gõ nhầm số tiền")
		@NotBlank @Size(max = 500)
		String reason) {
}
