package com.mocan.crm.customer;

import java.time.Instant;

import org.hibernate.annotations.SQLRestriction;

import com.mocan.crm.common.entity.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Khách đã xóa mềm tự bị loại khỏi mọi truy vấn qua entity này
@Getter
@Entity
@Table(name = "customers")
@SQLRestriction("deleted_at IS NULL")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class Customer extends BaseEntity {

	@Column(name = "full_name", nullable = false, length = 150)
	private String fullName;

	@Column(nullable = false, length = 20)
	private String phone;

	private String email;

	private String address;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private CustomerSource source;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private CustomerStatus status;

	@Column(name = "owner_id")
	private Long ownerId;

	@Column(name = "deleted_at")
	private Instant deletedAt;

	Customer(String fullName, String phone, String email, String address, CustomerSource source,
			CustomerStatus status, Long ownerId) {
		updateDetails(fullName, phone, email, address, source, status);
		this.ownerId = ownerId;
	}

	void updateDetails(String fullName, String phone, String email, String address, CustomerSource source,
			CustomerStatus status) {
		this.fullName = fullName.trim();
		this.phone = phone;
		this.email = blankToNull(email);
		this.address = blankToNull(address);
		this.source = source;
		this.status = status;
	}

	void assignOwner(Long ownerId) {
		this.ownerId = ownerId;
	}

	void softDelete(Instant now) {
		this.deletedAt = now;
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

}
