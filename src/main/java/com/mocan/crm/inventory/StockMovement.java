package com.mocan.crm.inventory;

import java.time.Instant;

import org.hibernate.annotations.Immutable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Một dòng thẻ kho. Ghi một lần, không sửa, không xóa; ghi nhầm thì ghi phiếu đảo
@Getter
@Entity
@Immutable
@Table(name = "stock_movements")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class StockMovement {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "warehouse_id", nullable = false)
	private Long warehouseId;

	@Column(name = "variant_id", nullable = false)
	private Long variantId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private StockMovementType type;

	// Dương là tăng tồn, âm là giảm
	@Column(nullable = false)
	private int quantity;

	@Column(name = "on_hand_after", nullable = false)
	private int onHandAfter;

	private String note;

	@Column(name = "reversal_of_id")
	private Long reversalOfId;

	// Nguồn phát sinh phiếu (ví dụ ORDER + id đơn); unique theo nguồn để không trừ kho hai lần
	@Column(name = "source_type")
	private String sourceType;

	@Column(name = "source_id")
	private Long sourceId;

	@Column(name = "created_by", nullable = false)
	private Long createdBy;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	StockMovement(Long warehouseId, Long variantId, StockMovementType type, int quantity, int onHandAfter,
			String note, Long reversalOfId, StockSource source, Long createdBy, Instant createdAt) {
		this.sourceType = source == null ? null : source.type();
		this.sourceId = source == null ? null : source.id();
		this.warehouseId = warehouseId;
		this.variantId = variantId;
		this.type = type;
		this.quantity = quantity;
		this.onHandAfter = onHandAfter;
		this.note = note == null || note.isBlank() ? null : note.trim();
		this.reversalOfId = reversalOfId;
		this.createdBy = createdBy;
		this.createdAt = createdAt;
	}

}
