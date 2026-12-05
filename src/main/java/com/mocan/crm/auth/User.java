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

	// Giữ id thay vì quan hệ JPA: tên nhóm lấy theo lô khi cần, tránh nạp Team thừa
	@Column(name = "team_id")
	private Long teamId;

	@Column(nullable = false)
	private boolean active = true;

	User(String email, String passwordHash, String fullName, Role role) {
		this(email, passwordHash, fullName, role, null);
	}

	User(String email, String passwordHash, String fullName, Role role, Long teamId) {
		this.passwordHash = passwordHash;
		updateProfile(email, fullName, role, teamId);
	}

	static String normalizeEmail(String email) {
		return email == null ? null : email.trim().toLowerCase();
	}

	void updateProfile(String email, String fullName, Role role, Long teamId) {
		this.email = normalizeEmail(email);
		this.fullName = fullName.trim();
		this.role = role;
		this.teamId = teamId;
	}

	void changePasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	void activate() {
		this.active = true;
	}

	void deactivate() {
		this.active = false;
	}

}
