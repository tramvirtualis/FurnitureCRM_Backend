package com.mocan.crm.customer;

import java.time.Instant;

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

// Một lần khách được tạo (fromStatus null) hoặc đổi trạng thái. Chỉ thêm, không sửa, không xóa
@Getter
@Entity
@Table(name = "customer_status_changes")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class CustomerStatusChange {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "customer_id", nullable = false, updatable = false)
	private Long customerId;

	@Enumerated(EnumType.STRING)
	@Column(name = "from_status", updatable = false)
	private CustomerStatus fromStatus;

	@Enumerated(EnumType.STRING)
	@Column(name = "to_status", nullable = false, updatable = false)
	private CustomerStatus toStatus;

	@Column(name = "changed_by", nullable = false, updatable = false)
	private Long changedBy;

	@Column(name = "changed_at", nullable = false, updatable = false)
	private Instant changedAt;

	CustomerStatusChange(Long customerId, CustomerStatus fromStatus, CustomerStatus toStatus, Long changedBy,
			Instant changedAt) {
		this.customerId = customerId;
		this.fromStatus = fromStatus;
		this.toStatus = toStatus;
		this.changedBy = changedBy;
		this.changedAt = changedAt;
	}

}
