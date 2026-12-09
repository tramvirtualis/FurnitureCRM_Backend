package com.mocan.crm.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.mocan.crm.common.entity.BaseEntity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Đơn bán lẻ cùng các dòng hàng (cùng một khối dữ liệu nên dùng quan hệ JPA).
// Tiền luôn tính lại ở đây từ các dòng, không nhận từ client
@Getter
@Entity
@Table(name = "orders")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class SalesOrder extends BaseEntity {

	@Column(name = "customer_id", nullable = false)
	private Long customerId;

	@Column(name = "owner_id", nullable = false)
	private Long ownerId;

	// Chi nhánh bán đơn này
	@Column(name = "store_id", nullable = false)
	private Long storeId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private OrderStatus status;

	@Column(nullable = false, precision = 15, scale = 0)
	private BigDecimal subtotal;

	@Column(nullable = false, precision = 15, scale = 0)
	private BigDecimal discount;

	@Column(nullable = false, precision = 15, scale = 0)
	private BigDecimal total;

	private String note;

	@Column(name = "cancel_reason")
	private String cancelReason;

	@Column(name = "created_by", nullable = false, updatable = false)
	private Long createdBy;

	@Column(name = "confirmed_at")
	private Instant confirmedAt;

	@Column(name = "delivered_at")
	private Instant deliveredAt;

	@Column(name = "cancelled_at")
	private Instant cancelledAt;

	@OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<SalesOrderLine> lines = new ArrayList<>();

	SalesOrder(Long createdBy) {
		this.createdBy = createdBy;
		this.status = OrderStatus.DRAFT;
		this.subtotal = BigDecimal.ZERO;
		this.discount = BigDecimal.ZERO;
		this.total = BigDecimal.ZERO;
	}

	// Mã hiển thị, ví dụ DH000123
	static String codeOf(Long id) {
		return id == null ? null : String.format("DH%06d", id);
	}

	void updateHeader(Long customerId, Long ownerId, Long storeId, String note) {
		this.customerId = customerId;
		this.ownerId = ownerId;
		this.storeId = storeId;
		this.note = note == null || note.isBlank() ? null : note.trim();
	}

	// Bỏ hết dòng cũ. Service flush ngay sau đó, vì Hibernate INSERT dòng mới trước khi DELETE dòng cũ
	// và sẽ vướng unique (order_id, variant_id, warehouse_id) nếu dòng mới trùng cặp với dòng cũ
	void clearLines() {
		lines.clear();
	}

	// discount đã được kiểm không vượt tổng các dòng
	void addLines(List<SalesOrderLine> newLines, BigDecimal discount) {
		newLines.forEach(line -> {
			line.attachTo(this);
			lines.add(line);
		});
		this.subtotal = lines.stream().map(SalesOrderLine::getLineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
		this.discount = discount;
		this.total = subtotal.subtract(discount);
	}

	void confirm(Instant now) {
		this.status = OrderStatus.CONFIRMED;
		this.confirmedAt = now;
	}

	void deliver(Instant now) {
		this.status = OrderStatus.DELIVERED;
		this.deliveredAt = now;
	}

	void cancel(String reason, Instant now) {
		this.status = OrderStatus.CANCELLED;
		this.cancelReason = reason.trim();
		this.cancelledAt = now;
	}

}
