package com.mocan.crm.support;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Xóa dữ liệu nghiệp vụ giữa các test (giữ schema và lịch sử Flyway).
 * Các test tích hợp dùng chung một PostgreSQL nên mỗi test tự dọn trước khi chạy.
 */
public final class DatabaseCleaner {

	private DatabaseCleaner() {
	}

	public static void clean(JdbcTemplate jdbcTemplate) {
		jdbcTemplate.execute("TRUNCATE order_lines, orders, stock_movements, inventories, warehouses, product_variants, products, customers, refresh_tokens, users, teams RESTART IDENTITY CASCADE");
	}

}
