package com.mocan.crm.auth;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Khi khởi động: nếu chưa có người dùng nào và đã cấu hình tài khoản admin đầu tiên thì tạo tài khoản đó.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class AdminBootstrap implements ApplicationRunner {

	private final BootstrapAdminProperties properties;
	private final UserService userService;

	@Override
	public void run(ApplicationArguments args) {
		if (!properties.isConfigured()) {
			return;
		}
		if (userService.createInitialAdminIfNoUsers(properties.email(), properties.password(),
				properties.fullNameOrDefault())) {
			log.info("Đã tạo tài khoản ADMIN đầu tiên: {}", User.normalizeEmail(properties.email()));
		}
	}

}
