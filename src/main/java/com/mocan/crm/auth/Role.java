package com.mocan.crm.auth;

/**
 * Vai trò người dùng nội bộ, khớp CHECK constraint {@code ck_users_role} của bảng users.
 */
public enum Role {
	ADMIN,
	MANAGER,
	SALE,
	DESIGNER
}
