package com.mocan.crm;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/**
 * Mỗi gói con trực tiếp của com.mocan.crm là một module. Test này không cần Spring context hay Docker.
 */
class ModularityTests {

	private static final ApplicationModules MODULES = ApplicationModules.of(CrmApplication.class);

	// Báo lỗi khi có vòng phụ thuộc giữa các module, hoặc một module dùng lớp nội bộ (gói con) của module khác
	@Test
	void shouldRespectModuleBoundaries() {
		MODULES.verify();
	}

	// Sinh sơ đồ PlantUML (toàn hệ thống và từng module) cùng mô tả module vào target/spring-modulith-docs
	@Test
	void shouldWriteModuleDiagrams() {
		new Documenter(MODULES).writeDocumentation();
	}

}
