package com.mocan.crm.payment;

import java.math.BigDecimal;
import java.time.Instant;

import com.mocan.crm.common.entity.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Một phiếu thu, hoàn hoặc đảo. Không có hàm sửa: phiếu đã ghi thì chỉ đảo bằng phiếu VOID
@Getter
@Entity
@Table(name = "payments")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class Payment extends BaseEntity {

	@Enumerated(EnumType.STRING)
	@Column(name = "source_type", nullable = false, updatable = false)
	private PaymentSourceType sourceType;

	@Column(name = "source_id", nullable = false, updatable = false)
	private Long sourceId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private PaymentType type;

	@Enumerated(EnumType.STRING)
	@Column(updatable = false)
	private PaymentMethod method;

	@Column(nullable = false, updatable = false, precision = 15, scale = 0)
	private BigDecimal amount;

	@Column(name = "paid_at", nullable = false, updatable = false)
	private Instant paidAt;

	@Column(updatable = false)
	private String reference;

	// Phiếu VOID: lý do hủy phiếu gốc
	@Column(updatable = false)
	private String note;

	@Column(name = "reversal_of_id", updatable = false)
	private Long reversalOfId;

	@Column(name = "idempotency_key", updatable = false)
	private String idempotencyKey;

	@Column(name = "created_by", nullable = false, updatable = false)
	private Long createdBy;

	static Payment entry(PaymentSourceType sourceType, Long sourceId, PaymentType type, PaymentMethod method,
			BigDecimal amount, Instant paidAt, String reference, String note, String idempotencyKey,
			Long createdBy) {
		Payment payment = new Payment();
		payment.sourceType = sourceType;
		payment.sourceId = sourceId;
		payment.type = type;
		payment.method = method;
		payment.amount = amount;
		payment.paidAt = paidAt;
		payment.reference = blankToNull(reference);
		payment.note = blankToNull(note);
		payment.idempotencyKey = idempotencyKey;
		payment.createdBy = createdBy;
		return payment;
	}

	// Phiếu đảo mang cùng số tiền với phiếu gốc, có hiệu lực từ lúc hủy
	static Payment voidOf(Payment original, String reason, Instant now, Long createdBy) {
		Payment payment = new Payment();
		payment.sourceType = original.sourceType;
		payment.sourceId = original.sourceId;
		payment.type = PaymentType.VOID;
		payment.amount = original.amount;
		payment.paidAt = now;
		payment.note = reason.trim();
		payment.reversalOfId = original.getId();
		payment.createdBy = createdBy;
		return payment;
	}

	// Ảnh hưởng tới số đã thu khi phiếu còn hiệu lực
	BigDecimal effect() {
		return switch (type) {
			case RECEIPT -> amount;
			case REFUND -> amount.negate();
			case VOID -> BigDecimal.ZERO;
		};
	}

	private static String blankToNull(String text) {
		return text == null || text.isBlank() ? null : text.trim();
	}

}
