package com.mocan.crm.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.mocan.crm.TestcontainersConfiguration;
import com.mocan.crm.auth.CurrentUser;
import com.mocan.crm.auth.Role;
import com.mocan.crm.common.error.BusinessException;
import com.mocan.crm.inventory.dto.StockAdjustmentRequest;
import com.mocan.crm.inventory.dto.StockMovementRequest;
import com.mocan.crm.support.DatabaseCleaner;

/**
 * Luật tồn kho khi nhiều request chạy cùng lúc và khi có hàng đang giữ cho đơn.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class InventoryConcurrencyTests {

	private static final int THREADS = 10;

	@Autowired
	private InventoryService inventoryService;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private CurrentUser manager;
	private long variant;
	private long warehouse;

	@BeforeEach
	void setUp() {
		DatabaseCleaner.clean(jdbcTemplate);
		long managerId = jdbcTemplate.queryForObject(
				"INSERT INTO users (email, password_hash, full_name, role) VALUES ('m@mocan.vn', 'x', 'Kho', 'MANAGER') RETURNING id",
				Long.class);
		manager = new CurrentUser(managerId, Role.MANAGER);
		long product = jdbcTemplate.queryForObject(
				"INSERT INTO products (name, category) VALUES ('Ghế Leo', 'CHAIR') RETURNING id", Long.class);
		variant = jdbcTemplate.queryForObject(
				"INSERT INTO product_variants (product_id, sku, name, price) VALUES (?, 'GH-LEO', 'Xanh', 1000) RETURNING id",
				Long.class, product);
		warehouse = jdbcTemplate.queryForObject(
				"INSERT INTO warehouses (code, name) VALUES ('Q1', 'Showroom') RETURNING id", Long.class);
	}

	@Test
	void shouldNeverOversell_whenIssuesRaceForLastUnits() throws Exception {
		inventoryService.receive(new StockMovementRequest(warehouse, variant, 5, null), manager);

		int succeeded = runConcurrently(
				() -> inventoryService.issue(new StockMovementRequest(warehouse, variant, 1, "Bán lẻ"), manager));

		assertThat(succeeded).isEqualTo(5);
		assertThat(level("on_hand")).isZero();
		assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM stock_movements WHERE type = 'ISSUE'",
				Long.class)).isEqualTo(5);
	}

	@Test
	void shouldNeverReserveMoreThanAvailable_whenReservationsRace() throws Exception {
		inventoryService.receive(new StockMovementRequest(warehouse, variant, 4, null), manager);

		int succeeded = runConcurrently(() -> {
			inventoryService.reserve(warehouse, variant, 1);
			return null;
		});

		assertThat(succeeded).isEqualTo(4);
		assertThat(level("reserved")).isEqualTo(4);
	}

	@Test
	void shouldKeepReservedUnitsOutOfIssuesAndAdjustments() {
		inventoryService.receive(new StockMovementRequest(warehouse, variant, 3, null), manager);
		inventoryService.reserve(warehouse, variant, 2);

		assertThatThrownBy(() -> inventoryService.issue(new StockMovementRequest(warehouse, variant, 2, "Bán"), manager))
				.extracting("code").isEqualTo(InventoryService.INVENTORY_INSUFFICIENT);
		assertThatThrownBy(() -> inventoryService.reserve(warehouse, variant, 2))
				.extracting("code").isEqualTo(InventoryService.INVENTORY_INSUFFICIENT);
		// Kiểm kê không được thấp hơn số đang giữ cho đơn
		assertThatThrownBy(() -> inventoryService.adjust(
				new StockAdjustmentRequest(warehouse, variant, 1, "Kiểm kê"), manager))
				.extracting("code").isEqualTo(InventoryService.INVALID_ADJUSTMENT);

		inventoryService.release(warehouse, variant, 2);
		inventoryService.issue(new StockMovementRequest(warehouse, variant, 2, "Bán"), manager);
		assertThat(level("on_hand")).isEqualTo(1);
	}

	@Test
	void shouldRejectReleasingMoreThanReserved() {
		inventoryService.receive(new StockMovementRequest(warehouse, variant, 3, null), manager);
		inventoryService.reserve(warehouse, variant, 1);

		assertThatThrownBy(() -> inventoryService.release(warehouse, variant, 2))
				.isInstanceOf(BusinessException.class)
				.extracting("code").isEqualTo(InventoryService.RESERVATION_MISMATCH);
		assertThat(level("reserved")).isEqualTo(1);
	}

	private int level(String column) {
		return jdbcTemplate.queryForObject(
				"SELECT " + column + " FROM inventories WHERE warehouse_id = ? AND variant_id = ?", Integer.class,
				warehouse, variant);
	}

	// Chạy THREADS lần cùng lúc; trả về số lần thành công. Lỗi khác "không đủ hàng" làm test fail
	private int runConcurrently(Callable<?> task) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(THREADS);
		CountDownLatch start = new CountDownLatch(1);
		try {
			List<Future<Boolean>> results = new ArrayList<>();
			for (int i = 0; i < THREADS; i++) {
				results.add(pool.submit(() -> {
					start.await();
					try {
						task.call();
						return true;
					} catch (BusinessException e) {
						assertThat(e.getCode()).isEqualTo(InventoryService.INVENTORY_INSUFFICIENT);
						return false;
					}
				}));
			}
			start.countDown();
			int succeeded = 0;
			for (Future<Boolean> result : results) {
				if (result.get()) {
					succeeded++;
				}
			}
			return succeeded;
		} finally {
			pool.shutdown();
		}
	}

}
