package com.mocan.crm.report;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.ActiveProfiles;

import com.mocan.crm.TestcontainersConfiguration;
import com.mocan.crm.common.config.JwtProperties;
import com.mocan.crm.support.DatabaseCleaner;
import com.mocan.crm.support.TestTokens;

import io.restassured.RestAssured;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class DashboardApiTests {

	private static final String SUMMARY = "/api/v1/dashboard/summary";
	private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private JwtEncoder jwtEncoder;

	@Autowired
	private JwtProperties jwtProperties;

	private long admin;
	private long managerA;
	private long saleA;
	private long saleB;
	private long designer;
	private long customerA;
	private long customerB;

	// Tháng theo giờ Việt Nam: mốc ngày 2 lúc trưa để không lệch tháng vì múi giờ
	private final YearMonth thisMonth = YearMonth.now(VN);
	private final Instant inThisMonth = thisMonth.atDay(2).atTime(12, 0).atZone(VN).toInstant();
	private final Instant inLastMonth = thisMonth.minusMonths(1).atDay(2).atTime(12, 0).atZone(VN).toInstant();
	private final Instant threeMonthsAgo = thisMonth.minusMonths(3).atDay(2).atTime(12, 0).atZone(VN).toInstant();

	@BeforeEach
	void setUp() {
		RestAssured.port = port;
		DatabaseCleaner.clean(jdbcTemplate);

		admin = insertUser("admin@mocan.vn", "ADMIN");
		managerA = insertUser("manager.a@mocan.vn", "MANAGER");
		saleA = insertUser("sale.a@mocan.vn", "SALE");
		saleB = insertUser("sale.b@mocan.vn", "SALE");
		designer = insertUser("designer@mocan.vn", "DESIGNER");
		long teamA = jdbcTemplate.queryForObject(
				"INSERT INTO teams (name, manager_id, store_id) VALUES ('Nhóm A', ?, 1) RETURNING id", Long.class, managerA);
		jdbcTemplate.update("UPDATE users SET team_id = ? WHERE id IN (?, ?)", teamA, managerA, saleA);

		customerA = insertCustomer("0911000001", saleA, inThisMonth);
		customerB = insertCustomer("0911000002", saleB, inThisMonth);
		insertCustomer("0911000003", saleA, threeMonthsAgo);
	}

	@Test
	void shouldSummarizeMoneyAndOrders_withinEachUsersScope() {
		// Sale A: đơn đã giao thu đủ trong tháng này
		long delivered = insertOrder(customerA, saleA, "DELIVERED", 20_000_000);
		insertPayment(delivered, "RECEIPT", 20_000_000, inThisMonth);
		// Sale A: đơn chờ giao, cọc tháng trước, còn nợ 6 triệu
		long confirmed = insertOrder(customerA, saleA, "CONFIRMED", 10_000_000);
		insertPayment(confirmed, "RECEIPT", 4_000_000, inLastMonth);
		// Sale A: đơn hủy còn giữ cọc 2 triệu; phiếu 1 triệu ghi sai đã bị đảo nên không tính
		long cancelled = insertOrder(customerA, saleA, "CANCELLED", 5_000_000);
		insertPayment(cancelled, "RECEIPT", 2_000_000, inLastMonth);
		long wrong = insertPayment(cancelled, "RECEIPT", 1_000_000, inLastMonth);
		insertVoid(wrong);
		// Sale B: đơn đã giao, thu 5 triệu rồi hoàn 1 triệu trong tháng này, còn nợ 4 triệu
		long deliveredB = insertOrder(customerB, saleB, "DELIVERED", 8_000_000);
		insertPayment(deliveredB, "RECEIPT", 5_000_000, inThisMonth);
		insertPayment(deliveredB, "REFUND", 1_000_000, inThisMonth);
		// Nháp không phải khoản phải thu
		insertOrder(customerB, saleB, "DRAFT", 3_000_000);

		summary(saleA, "SALE")
				.body("revenue.thisMonth", equalTo(20_000_000))
				.body("revenue.lastMonth", equalTo(6_000_000))
				.body("receivables.amount", equalTo(6_000_000))
				.body("receivables.orderCount", equalTo(1))
				.body("ordersAwaitingDelivery", equalTo(1))
				.body("refundsDue.amount", equalTo(2_000_000))
				.body("refundsDue.orderCount", equalTo(1))
				.body("newCustomers.thisMonth", equalTo(1));

		summary(saleB, "SALE")
				.body("revenue.thisMonth", equalTo(4_000_000))
				.body("revenue.lastMonth", equalTo(0))
				.body("receivables.amount", equalTo(4_000_000))
				.body("ordersAwaitingDelivery", equalTo(0))
				.body("refundsDue.orderCount", equalTo(0));

		// Trưởng nhóm A thấy số của cả nhóm (chỉ có sale A), không thấy sale B
		summary(managerA, "MANAGER")
				.body("revenue.thisMonth", equalTo(20_000_000))
				.body("receivables.amount", equalTo(6_000_000));

		summary(admin, "ADMIN")
				.body("revenue.thisMonth", equalTo(24_000_000))
				.body("revenue.lastMonth", equalTo(6_000_000))
				.body("receivables.amount", equalTo(10_000_000))
				.body("receivables.orderCount", equalTo(2))
				.body("newCustomers.thisMonth", equalTo(2));
	}

	@Test
	void shouldFilterByStore_andAlwaysCompareRevenueAcrossStores() {
		// Sale B thuộc nhóm ở chi nhánh Hà Nội; đơn của sale B bán ở Hà Nội
		long hanoi = jdbcTemplate.queryForObject(
				"INSERT INTO stores (code, name) VALUES ('HN', 'Chi nhánh Hà Nội') RETURNING id", Long.class);
		jdbcTemplate.queryForObject("INSERT INTO stores (code, name, active) VALUES ('OLD', 'Đã đóng', false) RETURNING id",
				Long.class);
		long teamB = jdbcTemplate.queryForObject(
				"INSERT INTO teams (name, store_id) VALUES ('Nhóm B', ?) RETURNING id", Long.class, hanoi);
		jdbcTemplate.update("UPDATE users SET team_id = ? WHERE id = ?", teamB, saleB);

		long main = insertOrder(customerA, saleA, "DELIVERED", 20_000_000);
		insertPayment(main, "RECEIPT", 20_000_000, inThisMonth);
		long north = insertOrder(customerB, saleB, "CONFIRMED", 9_000_000);
		jdbcTemplate.update("UPDATE orders SET store_id = ? WHERE id = ?", hanoi, north);
		insertPayment(north, "RECEIPT", 3_000_000, inThisMonth);

		long warehouseHn = jdbcTemplate.queryForObject(
				"INSERT INTO warehouses (code, name, store_id) VALUES ('HN1', 'Kho Hà Nội', ?) RETURNING id",
				Long.class, hanoi);
		long warehouseMain = jdbcTemplate.queryForObject(
				"INSERT INTO warehouses (code, name, store_id) VALUES ('Q1', 'Showroom Quận 1', 1) RETURNING id",
				Long.class);
		long product = jdbcTemplate.queryForObject(
				"INSERT INTO products (name, category) VALUES ('Sofa Elba', 'SOFA') RETURNING id", Long.class);
		insertStock(warehouseHn, product, "SF-HN", 1, 0);
		insertStock(warehouseMain, product, "SF-Q1", 2, 0);

		// Không lọc: chi nhánh nhiều tiền trước, chi nhánh đã đóng không có tiền thì không hiện
		summary(admin, "ADMIN")
				.body("revenue.thisMonth", equalTo(23_000_000))
				.body("revenueByStore.storeName", contains("Chi nhánh chính", "Chi nhánh Hà Nội"))
				.body("revenueByStore.amount", contains(20_000_000, 3_000_000))
				.body("lowStock.count", equalTo(2));

		as(admin, "ADMIN").queryParam("storeId", hanoi).when().get(SUMMARY).then().statusCode(200)
				.body("revenue.thisMonth", equalTo(3_000_000))
				.body("receivables.amount", equalTo(6_000_000))
				.body("ordersAwaitingDelivery", equalTo(1))
				// Khách tính theo chi nhánh của nhóm sale phụ trách
				.body("newCustomers.thisMonth", equalTo(1))
				.body("lowStock.items.sku", contains("SF-HN"))
				// So sánh giữa các chi nhánh không bị bộ lọc làm mất
				.body("revenueByStore", hasSize(2));

		// Sale A lọc chi nhánh khác: không có gì của mình ở đó
		as(saleA, "SALE").queryParam("storeId", hanoi).when().get(SUMMARY).then().statusCode(200)
				.body("revenue.thisMonth", equalTo(0))
				.body("revenueByStore.amount", contains(20_000_000, 0));
	}

	@Test
	void shouldListSixMonthsOfRevenue_oldestFirst_includingEmptyMonths() {
		long order = insertOrder(customerA, saleA, "DELIVERED", 9_000_000);
		insertPayment(order, "RECEIPT", 3_000_000, threeMonthsAgo);
		insertPayment(order, "RECEIPT", 6_000_000, inThisMonth);

		summary(admin, "ADMIN")
				.body("revenue.months", hasSize(6))
				.body("revenue.months.month", contains(
						thisMonth.minusMonths(5).toString(), thisMonth.minusMonths(4).toString(),
						thisMonth.minusMonths(3).toString(), thisMonth.minusMonths(2).toString(),
						thisMonth.minusMonths(1).toString(), thisMonth.toString()))
				.body("revenue.months.amount", contains(0, 0, 3_000_000, 0, 0, 6_000_000));
	}

	@Test
	void shouldListLowStock_byAvailableQuantity_skippingDeletedVariants() {
		long warehouse = jdbcTemplate.queryForObject(
				"INSERT INTO warehouses (code, name) VALUES ('Q1', 'Showroom Quận 1') RETURNING id", Long.class);
		long product = jdbcTemplate.queryForObject(
				"INSERT INTO products (name, category) VALUES ('Sofa Elba', 'SOFA') RETURNING id", Long.class);
		insertStock(warehouse, product, "SF-XAM", 5, 3);
		insertStock(warehouse, product, "SF-KEM", 10, 0);
		insertStock(warehouse, product, "SF-BE", 0, 0);
		long deleted = insertStock(warehouse, product, "SF-CU", 1, 0);
		jdbcTemplate.update("UPDATE product_variants SET deleted_at = now() WHERE id = ?", deleted);

		summary(saleA, "SALE")
				.body("lowStock.threshold", equalTo(3))
				.body("lowStock.count", equalTo(2))
				.body("lowStock.items.sku", contains("SF-BE", "SF-XAM"))
				.body("lowStock.items[1].available", equalTo(2))
				.body("lowStock.items[1].warehouseName", equalTo("Showroom Quận 1"))
				.body("lowStock.items[1].productId", equalTo((int) product))
				.body("onboarding.hasProducts", equalTo(true))
				.body("onboarding.hasStock", equalTo(true))
				.body("onboarding.hasOrders", equalTo(false));
	}

	@Test
	void shouldStartEmpty_forANewCompany() {
		summary(admin, "ADMIN")
				.body("revenue.thisMonth", equalTo(0))
				.body("revenue.months.amount", contains(0, 0, 0, 0, 0, 0))
				.body("receivables.orderCount", equalTo(0))
				.body("lowStock.count", equalTo(0))
				.body("lowStock.items", hasSize(0))
				.body("onboarding.hasProducts", equalTo(false))
				.body("onboarding.hasStock", equalTo(false))
				.body("onboarding.hasOrders", equalTo(false));
	}

	@Test
	void shouldSplitRevenueByMethod_andCustomersBySource_withinScope() {
		long order = insertOrder(customerA, saleA, "DELIVERED", 30_000_000);
		insertPayment(order, "RECEIPT", 10_000_000, inLastMonth, "BANK_TRANSFER");
		insertPayment(order, "RECEIPT", 15_000_000, inThisMonth, "CASH");
		insertPayment(order, "REFUND", 2_000_000, inThisMonth, "CASH");
		long wrong = insertPayment(order, "RECEIPT", 4_000_000, inThisMonth, "CARD");
		insertVoid(wrong);
		// Ngoài 6 tháng thì không tính
		insertPayment(order, "RECEIPT", 1_000_000, thisMonth.minusMonths(7).atDay(2).atTime(12, 0).atZone(VN).toInstant(),
				"CARD");
		long orderB = insertOrder(customerB, saleB, "DELIVERED", 5_000_000);
		insertPayment(orderB, "RECEIPT", 5_000_000, inThisMonth, "CARD");
		jdbcTemplate.update("UPDATE customers SET source = 'FACEBOOK' WHERE id = ?", customerA);

		// Đủ mọi hình thức, mọi nguồn theo thứ tự cố định (màu đi theo nhóm, không theo thứ hạng)
		summary(saleA, "SALE")
				.body("revenueByMethod.method", contains("CASH", "BANK_TRANSFER", "CARD"))
				.body("revenueByMethod.amount", contains(13_000_000, 10_000_000, 0))
				.body("customersBySource.source",
						contains("FACEBOOK", "TIKTOK", "WEBSITE", "REFERRAL", "SHOWROOM", "OTHER"))
				.body("customersBySource.count", contains(1, 0, 0, 0, 1, 0));

		summary(admin, "ADMIN")
				.body("revenueByMethod.amount", contains(13_000_000, 10_000_000, 5_000_000))
				.body("customersBySource.count", contains(1, 0, 0, 0, 2, 0));
	}

	@Test
	void shouldMeasureConversionOrderCycleAndCollection() {
		long oldCustomer = jdbcTemplate.queryForObject(
				"SELECT id FROM customers WHERE phone = '0911000003'", Long.class);
		// Khách A tạo tháng trước, chuyển thành đã mua tháng này
		jdbcTemplate.update("UPDATE customers SET created_at = ?, status = 'CUSTOMER' WHERE id = ?",
				Timestamp.from(inLastMonth), customerA);
		insertStatusChange(customerA, null, "LEAD", inLastMonth);
		insertStatusChange(customerA, "LEAD", "CUSTOMER", inThisMonth);
		// Khách cũ ngừng chăm sóc: không phải chuyển đổi
		jdbcTemplate.update("UPDATE customers SET status = 'INACTIVE' WHERE id = ?", oldCustomer);
		insertStatusChange(oldCustomer, "CUSTOMER", "INACTIVE", inThisMonth);
		// Khách B tạo thẳng là đã mua (khách mua ngay tại showroom): không tính là chuyển đổi
		jdbcTemplate.update("UPDATE customers SET status = 'CUSTOMER' WHERE id = ?", customerB);
		insertStatusChange(customerB, null, "CUSTOMER", inThisMonth);

		// Đơn 1: xác nhận sau 2 ngày, giao sau 5 ngày nữa, thu 6/10 triệu
		Instant created = inLastMonth;
		long first = insertOrderAt(customerA, saleA, 10_000_000, created, created.plus(Duration.ofDays(2)),
				created.plus(Duration.ofDays(7)));
		insertPayment(first, "RECEIPT", 6_000_000, created.plus(Duration.ofDays(7)));
		// Đơn 2: xác nhận sau 1 ngày, chưa giao
		insertOrderAt(customerA, saleA, 4_000_000, inThisMonth, inThisMonth.plus(Duration.ofDays(1)), null);

		double daysToConvert = Math.round(Duration.between(inLastMonth, inThisMonth).toHours() / 24.0 * 10) / 10.0;
		summary(saleA, "SALE")
				.body("customerFunnel.total", equalTo(2))
				.body("customerFunnel.customers", equalTo(1))
				.body("customerFunnel.inactive", equalTo(1))
				.body("customerFunnel.leads", equalTo(0))
				.body("customerFunnel.convertedThisMonth", equalTo(1))
				.body("customerFunnel.convertedLastMonth", equalTo(0))
				.body("customerFunnel.avgDaysToConvert", equalTo((float) daysToConvert))
				.body("orderCycle.avgDaysToConfirm", equalTo(1.5f))
				.body("orderCycle.confirmedCount", equalTo(2))
				.body("orderCycle.avgDaysToDeliver", equalTo(5.0f))
				.body("orderCycle.deliveredCount", equalTo(1))
				.body("collection.billed", equalTo(10_000_000))
				.body("collection.collected", equalTo(6_000_000))
				.body("collection.orderCount", equalTo(1));

		// Sale B: chưa có đơn nào thì không có số ngày trung bình (null, không phải 0)
		summary(saleB, "SALE")
				.body("customerFunnel.convertedThisMonth", equalTo(0))
				.body("customerFunnel.avgDaysToConvert", nullValue())
				.body("orderCycle.avgDaysToConfirm", nullValue())
				.body("collection.billed", equalTo(0));
	}

	@Test
	void shouldRequireSalesRole() {
		given().when().get(SUMMARY).then().statusCode(401);
		as(designer, "DESIGNER").when().get(SUMMARY).then().statusCode(403).body("code", equalTo("FORBIDDEN"));
	}

	// ----- Hỗ trợ -----

	private ValidatableResponse summary(long userId, String role) {
		return as(userId, role).when().get(SUMMARY).then().statusCode(200);
	}

	private RequestSpecification as(long userId, String role) {
		return given().auth().oauth2(TestTokens.accessToken(jwtEncoder, jwtProperties, userId, role));
	}

	private long insertUser(String email, String role) {
		return jdbcTemplate.queryForObject(
				"INSERT INTO users (email, password_hash, full_name, role) VALUES (?, 'x', ?, ?) RETURNING id",
				Long.class, email, email, role);
	}

	private long insertCustomer(String phone, long ownerId, Instant createdAt) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO customers (full_name, phone, source, owner_id, created_at)
				VALUES ('Khách', ?, 'SHOWROOM', ?, ?) RETURNING id
				""", Long.class, phone, ownerId, Timestamp.from(createdAt));
	}

	// Không cần dòng hàng: báo cáo chỉ đọc trạng thái, tổng tiền và người phụ trách
	private long insertOrder(long customerId, long ownerId, String status, long total) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO orders (store_id, customer_id, owner_id, status, subtotal, discount, total, created_by)
				VALUES (1, ?, ?, ?, ?, 0, ?, ?) RETURNING id
				""", Long.class, customerId, ownerId, status, total, total, ownerId);
	}

	private long insertPayment(long orderId, String type, long amount, Instant paidAt) {
		return insertPayment(orderId, type, amount, paidAt, "CASH");
	}

	private long insertPayment(long orderId, String type, long amount, Instant paidAt, String method) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO payments (source_type, source_id, type, method, amount, paid_at, created_by)
				VALUES ('ORDER', ?, ?, ?, ?, ?, ?) RETURNING id
				""", Long.class, orderId, type, method, amount, Timestamp.from(paidAt), admin);
	}

	private long insertOrderAt(long customerId, long ownerId, long total, Instant createdAt, Instant confirmedAt,
			Instant deliveredAt) {
		String status = deliveredAt != null ? "DELIVERED" : confirmedAt != null ? "CONFIRMED" : "DRAFT";
		return jdbcTemplate.queryForObject("""
				INSERT INTO orders (store_id, customer_id, owner_id, status, subtotal, discount, total, created_by,
				                    created_at, confirmed_at, delivered_at)
				VALUES (1, ?, ?, ?, ?, 0, ?, ?, ?, ?, ?) RETURNING id
				""", Long.class, customerId, ownerId, status, total, total, ownerId, Timestamp.from(createdAt),
				confirmedAt == null ? null : Timestamp.from(confirmedAt),
				deliveredAt == null ? null : Timestamp.from(deliveredAt));
	}

	private void insertStatusChange(long customerId, String from, String to, Instant at) {
		jdbcTemplate.update("""
				INSERT INTO customer_status_changes (customer_id, from_status, to_status, changed_by, changed_at)
				VALUES (?, ?, ?, ?, ?)
				""", customerId, from, to, admin, Timestamp.from(at));
	}

	private void insertVoid(long paymentId) {
		jdbcTemplate.update("""
				INSERT INTO payments (source_type, source_id, type, amount, paid_at, reversal_of_id, note, created_by)
				SELECT source_type, source_id, 'VOID', amount, paid_at, id, 'Ghi nhầm', ? FROM payments WHERE id = ?
				""", admin, paymentId);
	}

	private long insertStock(long warehouseId, long productId, String sku, int onHand, int reserved) {
		long variant = jdbcTemplate.queryForObject(
				"INSERT INTO product_variants (product_id, sku, name, price) VALUES (?, ?, ?, 1000000) RETURNING id",
				Long.class, productId, sku, sku);
		jdbcTemplate.update("INSERT INTO inventories (warehouse_id, variant_id, on_hand, reserved) VALUES (?, ?, ?, ?)",
				warehouseId, variant, onHand, reserved);
		return variant;
	}

}
