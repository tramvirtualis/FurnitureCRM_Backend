package com.mocan.crm.auth;

import com.mocan.crm.common.entity.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class User extends BaseEntity {

	// Luôn lưu chữ thường để so khớp email không phân biệt hoa thường
	@Column(nullable = false, unique = true)
	private String email;

	@Column(name = "password_hash", nullable = false)
	private String passwordHash;

	@Column(name = "full_name", nullable = false)
	private String fullName;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private Role role;

	// Nhóm sẽ được map thành quan hệ khi làm tính năng quản lý nhóm
	@Column(name = "team_id")
	private Long teamId;

	@Column(nullable = false)
	private boolean active = true;

	User(String email, String passwordHash, String fullName, Role role) {
		this.email = normalizeEmail(email);
		this.passwordHash = passwordHash;
		this.fullName = fullName;
		this.role = role;
	}

	static String normalizeEmail(String email) {
		return email == null ? null : email.trim().toLowerCase();
	}

	void deactivate() {
		this.active = false;
	}

}
