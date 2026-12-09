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
		jdbcTemplate.execute("TRUNCATE payments, order_lines, orders, stock_movements, inventories, warehouses, product_variant_options, product_variants, products, category_attributes, product_attribute_values, product_attributes, project_stage_changes, projects, customer_status_changes, customers, refresh_tokens, users, teams RESTART IDENTITY CASCADE");
	}

}
