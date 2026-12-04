package com.mocan.crm.auth;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint chỉ có trong test, dùng để kiểm tra @PreAuthorize theo vai trò khi chưa có tính năng thật nào giới hạn vai trò.
 */
@RestController
class AdminOnlyTestController {

	static final String PATH = "/api/v1/test/admin-only";

	@GetMapping(PATH)
	@PreAuthorize("hasRole('ADMIN')")
	String adminOnly() {
		return "ok";
	}

}
