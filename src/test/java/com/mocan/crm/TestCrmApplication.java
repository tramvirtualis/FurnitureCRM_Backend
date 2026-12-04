package com.mocan.crm;

import org.springframework.boot.SpringApplication;

/**
 * Chạy app với PostgreSQL / Redis từ Testcontainers, không cần docker compose:
 * {@code ./mvnw spring-boot:test-run}
 */
public class TestCrmApplication {

	public static void main(String[] args) {
		SpringApplication.from(CrmApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
