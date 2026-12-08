package com.mocan.crm.payment.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.mocan.crm.payment.PaymentMethod;
import com.mocan.crm.payment.PaymentType;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Ghi một phiếu thu hoặc phiếu hoàn tiền. Hủy phiếu ghi sai dùng API /void, không gửi type VOID ở đây.
 */
public record PaymentRequest(
		@Schema(description = "RECEIPT: khách trả tiền; REFUND: trả lại tiền cho khách", example = "RECEIPT")
		@NotNull
		PaymentType type,

		@Schema(example = "BANK_TRANSFER")
		@NotNull
		PaymentMethod method,

		@Schema(description = "VND, luôn dương", example = "10000000")
		@NotNull @Positive @Digits(integer = 15, fraction = 0)
		BigDecimal amount,

		@Schema(description = "Lúc khách trả tiền; bỏ trống là bây giờ; không được ở tương lai",
				example = "2026-12-08T03:00:00Z")
		Instant paidAt,

		@Schema(description = "Mã giao dịch ngân hàng, số biên lai...", example = "FT26342001")
		@Size(max = 100)
		String reference,

		@Schema(example = "Đặt cọc giữ hàng")
		@Size(max = 500)
		String note) {
}
