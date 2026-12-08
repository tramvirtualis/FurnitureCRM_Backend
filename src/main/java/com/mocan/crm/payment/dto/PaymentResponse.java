package com.mocan.crm.payment.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.mocan.crm.payment.PaymentMethod;
import com.mocan.crm.payment.PaymentType;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Một phiếu thu hoặc hoàn tiền. Phiếu đảo không hiện thành dòng riêng mà gộp vào phiếu gốc (voided...).
 */
public record PaymentResponse(
		Long id,
		@Schema(description = "RECEIPT hoặc REFUND")
		PaymentType type,
		PaymentMethod method,
		@Schema(example = "10000000")
		BigDecimal amount,
		Instant paidAt,
		String reference,
		String note,
		Long createdById,
		String createdByName,
		Instant createdAt,
		@Schema(description = "true: phiếu đã bị hủy, không còn tính vào số đã thu")
		boolean voided,
		String voidReason,
		Instant voidedAt,
		String voidedByName) {
}
