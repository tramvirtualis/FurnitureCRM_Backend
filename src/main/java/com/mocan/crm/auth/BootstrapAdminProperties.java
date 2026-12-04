package com.mocan.crm.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Tài khoản ADMIN đầu tiên, đọc từ {@code app.bootstrap.admin}
 * (biến môi trường APP_BOOTSTRAP_ADMIN_EMAIL, APP_BOOTSTRAP_ADMIN_PASSWORD, APP_BOOTSTRAP_ADMIN_FULL_NAME).
 * Bỏ trống email hoặc mật khẩu thì không tạo.
 */
@ConfigurationProperties(prefix = "app.bootstrap.admin")
record BootstrapAdminProperties(String email, String password, String fullName) {

	boolean isConfigured() {
		return email != null && !email.isBlank() && password != null && !password.isBlank();
	}

	String fullNameOrDefault() {
		return fullName == null || fullName.isBlank() ? "Quản trị viên" : fullName;
	}

}
