package com.mocan.crm.payment;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class PaymentApiTests {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private JwtEncoder jwtEncoder;

	@Autowired
	private JwtProperties jwtProperties;

	// Nhóm A: managerA quản lý saleA. saleB thuộc nhóm khác.
	private long admin;
	private long managerA;
	private long saleA;
	private long saleB;
	private long designer;

	private long customerA;

	@BeforeEach
	void setUp() {
		RestAssured.port = port;
		DatabaseCleaner.clean(jdbcTemplate);

		admin = insertUser("admin@mocan.vn", "Quản trị", "ADMIN");
		managerA = insertUser("manager.a@mocan.vn", "Trưởng nhóm A", "MANAGER");
		saleA = insertUser("sale.a@mocan.vn", "Sale A", "SALE");
		saleB = insertUser("sale.b@mocan.vn", "Sale B", "SALE");
		designer = insertUser("designer@mocan.vn", "Thiết kế", "DESIGNER");
		long teamA = jdbcTemplate.queryForObject(
				"INSERT INTO teams (name, manager_id, store_id) VALUES ('Nhóm A', ?, 1) RETURNING id", Long.class, managerA);
		jdbcTemplate.update("UPDATE users SET team_id = ? WHERE id IN (?, ?)", teamA, managerA, saleA);
		customerA = jdbcTemplate.queryForObject(
				"INSERT INTO customers (full_name, phone, source, owner_id) VALUES ('Nguyễn Thị Lan', '0911000001', 'SHOWROOM', ?) RETURNING id",
				Long.class, saleA);
	}

	@Test
	void shouldTrackDepositAndBalance_untilFullyPaid() {
		long order = insertOrder(saleA, "CONFIRMED", 27_500_000);

		as(saleA, "SALE").when().get(payments(order))
				.then().statusCode(200)
				.body("orderCode", equalTo("DH" + String.format("%06d", order)))
				.body("total", equalTo(27_500_000))
				.body("paid", equalTo(0))
				.body("remaining", equalTo(27_500_000))
				.body("status", equalTo("UNPAID"))
				.body("payments", hasSize(0));

		as(saleA, "SALE").body(receipt("BANK_TRANSFER", 10_000_000, "FT2612070001"))
				.when().post(payments(order))
				.then().statusCode(201)
				.body("paid", equalTo(10_000_000))
				.body("remaining", equalTo(17_500_000))
				.body("status", equalTo("PARTIALLY_PAID"))
				.body("payments[0].type", equalTo("RECEIPT"))
				.body("payments[0].method", equalTo("BANK_TRANSFER"))
				.body("payments[0].reference", equalTo("FT2612070001"))
				.body("payments[0].createdByName", equalTo("Sale A"))
				.body("payments[0].paidAt", notNullValue());

		// Thu vượt số còn lại bị từ chối, kể cả 1 đồng
		as(saleA, "SALE").body(receipt("CASH", 17_500_001, null))
				.when().post(payments(order))
				.then().statusCode(409)
				.body("code", equalTo("PAYMENT_EXCEEDS_BALANCE"))
				.body("detail", containsString("17.500.000"));

		as(saleA, "SALE").body(receipt("CASH", 17_500_000, null))
				.when().post(payments(order))
				.then().statusCode(201)
				.body("paid", equalTo(27_500_000))
				.body("remaining", equalTo(0))
				.body("status", equalTo("PAID"))
				.body("payments", hasSize(2));

		// Đơn đã giao vẫn xem được, đã đủ thì không thu thêm
		jdbcTemplate.update("UPDATE orders SET status = 'DELIVERED' WHERE id = ?", order);
		as(saleA, "SALE").body(receipt("CASH", 1, null)).when().post(payments(order))
				.then().statusCode(409).body("code", equalTo("PAYMENT_EXCEEDS_BALANCE"));
	}

	@Test
	void shouldOnlyCollectOnConfirmedOrDeliveredOrders() {
		long draft = insertOrder(saleA, "DRAFT", 5_000_000);
		long cancelled = insertOrder(saleA, "CANCELLED", 5_000_000);
		long delivered = insertOrder(saleA, "DELIVERED", 5_000_000);

		as(saleA, "SALE").body(receipt("CASH", 1_000_000, null)).when().post(payments(draft))
				.then().statusCode(409).body("code", equalTo("PAYMENT_NOT_ALLOWED"));
		as(saleA, "SALE").body(receipt("CASH", 1_000_000, null)).when().post(payments(cancelled))
				.then().statusCode(409).body("code", equalTo("PAYMENT_NOT_ALLOWED"));
		as(saleA, "SALE").body(receipt("CASH", 1_000_000, null)).when().post(payments(delivered))
				.then().statusCode(201);
	}

	@Test
	void shouldRefundCancelledOrder_upToWhatWasPaid() {
		long order = insertOrder(saleA, "CONFIRMED", 20_000_000);
		record(saleA, "SALE", order, receipt("CASH", 6_000_000, null));
		jdbcTemplate.update("UPDATE orders SET status = 'CANCELLED' WHERE id = ?", order);

		as(saleA, "SALE").when().get(payments(order))
				.then().body("status", equalTo("REFUND_DUE")).body("paid", equalTo(6_000_000));

		as(saleA, "SALE").body(refund(6_000_001)).when().post(payments(order))
				.then().statusCode(409).body("code", equalTo("PAYMENT_EXCEEDS_BALANCE"));
		as(saleA, "SALE").body(refund(4_000_000)).when().post(payments(order))
				.then().statusCode(201)
				.body("paid", equalTo(2_000_000))
				.body("status", equalTo("REFUND_DUE"));
		as(saleA, "SALE").body(refund(2_000_000)).when().post(payments(order))
				.then().statusCode(201)
				.body("paid", equalTo(0))
				.body("status", equalTo("UNPAID"))
				.body("payments.type", equalTo(List.of("RECEIPT", "REFUND", "REFUND")));

		// Chưa thu đồng nào thì không có gì để hoàn
		long unpaid = insertOrder(saleA, "CONFIRMED", 1_000_000);
		as(saleA, "SALE").body(refund(1)).when().post(payments(unpaid))
				.then().statusCode(409).body("code", equalTo("PAYMENT_EXCEEDS_BALANCE"));
	}

	@Test
	void shouldVoidWrongEntry_withReason_onlyByAdminOrManager() {
		long order = insertOrder(saleA, "CONFIRMED", 10_000_000);
		long wrong = record(saleA, "SALE", order, receipt("CASH", 8_000_000, null))
				.jsonPath().getLong("payments[0].id");
		String voidPath = payments(order) + "/" + wrong + "/void";

		as(saleA, "SALE").body(Map.of("reason", "Gõ nhầm số")).when().post(voidPath)
				.then().statusCode(403);
		as(managerA, "MANAGER").body(Map.of("reason", " ")).when().post(voidPath)
				.then().statusCode(400).body("code", equalTo("VALIDATION_FAILED"));

		as(managerA, "MANAGER").body(Map.of("reason", "Gõ nhầm số")).when().post(voidPath)
				.then().statusCode(200)
				.body("paid", equalTo(0))
				.body("status", equalTo("UNPAID"))
				.body("payments", hasSize(1))
				.body("payments[0].voided", equalTo(true))
				.body("payments[0].voidReason", equalTo("Gõ nhầm số"))
				.body("payments[0].voidedByName", equalTo("Trưởng nhóm A"));
		as(managerA, "MANAGER").body(Map.of("reason", "Lần nữa")).when().post(voidPath)
				.then().statusCode(409).body("code", equalTo("PAYMENT_ALREADY_VOIDED"));

		// Phiếu thu không bao giờ bị xóa: phiếu gốc vẫn còn, kèm phiếu đảo
		assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM payments", Long.class)).isEqualTo(2);

		// Hủy phiếu thu sau khi đã hoàn tiền thì số đã thu thành âm: bị chặn
		long other = insertOrder(saleA, "CONFIRMED", 5_000_000);
		long paid = record(saleA, "SALE", other, receipt("CASH", 5_000_000, null))
				.jsonPath().getLong("payments[0].id");
		jdbcTemplate.update("UPDATE orders SET status = 'CANCELLED' WHERE id = ?", other);
		record(saleA, "SALE", other, refund(5_000_000));
		as(admin, "ADMIN").body(Map.of("reason", "Nhầm")).when().post(payments(other) + "/" + paid + "/void")
				.then().statusCode(409).body("code", equalTo("PAYMENT_EXCEEDS_BALANCE"));
	}

	@Test
	void shouldNotCreateDuplicate_whenSameIdempotencyKeyIsSentTwice() {
		long order = insertOrder(saleA, "CONFIRMED", 10_000_000);

		for (int i = 0; i < 2; i++) {
			as(saleA, "SALE").header("Idempotency-Key", "f0e1d2c3-click")
					.body(receipt("CASH", 3_000_000, null)).when().post(payments(order))
					.then().statusCode(201)
					.body("paid", equalTo(3_000_000))
					.body("payments", hasSize(1));
		}
		// Khóa khác là phiếu khác
		as(saleA, "SALE").header("Idempotency-Key", "another-click")
				.body(receipt("CASH", 3_000_000, null)).when().post(payments(order))
				.then().statusCode(201).body("payments", hasSize(2));
	}

	@Test
	void shouldValidateInput() {
		long order = insertOrder(saleA, "CONFIRMED", 10_000_000);

		Map<String, Object> zero = receipt("CASH", 0, null);
		as(saleA, "SALE").body(zero).when().post(payments(order))
				.then().statusCode(400).body("errors[0].field", equalTo("amount"));

		Map<String, Object> noMethod = receipt("CASH", 1_000, null);
		noMethod.remove("method");
		as(saleA, "SALE").body(noMethod).when().post(payments(order))
				.then().statusCode(400).body("errors[0].field", equalTo("method"));

		Map<String, Object> future = receipt("CASH", 1_000, null);
		future.put("paidAt", "2999-01-01T00:00:00Z");
		as(saleA, "SALE").body(future).when().post(payments(order))
				.then().statusCode(422).body("code", equalTo("PAYMENT_DATE_IN_FUTURE"));
	}

	@Test
	void shouldLimitPaymentsToOrdersInScope() {
		long ownOrder = insertOrder(saleA, "CONFIRMED", 10_000_000);
		long otherTeamOrder = insertOrder(saleB, "CONFIRMED", 10_000_000);

		given().when().get(payments(ownOrder)).then().statusCode(401);
		as(designer, "DESIGNER").when().get(payments(ownOrder)).then().statusCode(403);
		as(designer, "DESIGNER").body(receipt("CASH", 1_000, null)).when().post(payments(ownOrder))
				.then().statusCode(403);

		as(saleB, "SALE").when().get(payments(ownOrder))
				.then().statusCode(404).body("code", equalTo("ORDER_NOT_FOUND"));
		as(saleB, "SALE").body(receipt("CASH", 1_000, null)).when().post(payments(ownOrder))
				.then().statusCode(404);
		as(managerA, "MANAGER").when().get(payments(otherTeamOrder)).then().statusCode(404);
		as(managerA, "MANAGER").body(receipt("CASH", 1_000, null)).when().post(payments(ownOrder))
				.then().statusCode(201);
		as(admin, "ADMIN").when().get(payments(otherTeamOrder)).then().statusCode(200);
	}

	private Response record(long userId, String role, long orderId, Map<String, Object> body) {
		Response response = as(userId, role).body(body).when().post(payments(orderId));
		response.then().statusCode(201);
		return response;
	}

	private long insertUser(String email, String fullName, String role) {
		return jdbcTemplate.queryForObject(
				"INSERT INTO users (email, password_hash, full_name, role) VALUES (?, 'x', ?, ?) RETURNING id",
				Long.class, email, fullName, role);
	}

	// Đơn không cần dòng hàng cho test thanh toán: chỉ cần trạng thái và tổng tiền
	private long insertOrder(long ownerId, String status, long total) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO orders (store_id, customer_id, owner_id, status, subtotal, discount, total, created_by)
				VALUES (1, ?, ?, ?, ?, 0, ?, ?) RETURNING id
				""", Long.class, customerA, ownerId, status, total, total, ownerId);
	}

	private RequestSpecification as(long userId, String role) {
		return given().auth().oauth2(TestTokens.accessToken(jwtEncoder, jwtProperties, userId, role))
				.contentType(ContentType.JSON);
	}

	private static String payments(long orderId) {
		return "/api/v1/orders/" + orderId + "/payments";
	}

	private static Map<String, Object> receipt(String method, long amount, String reference) {
		Map<String, Object> body = new HashMap<>();
		body.put("type", "RECEIPT");
		body.put("method", method);
		body.put("amount", amount);
		if (reference != null) {
			body.put("reference", reference);
		}
		return body;
	}

	private static Map<String, Object> refund(long amount) {
		Map<String, Object> body = receipt("BANK_TRANSFER", amount, null);
		body.put("type", "REFUND");
		return body;
	}

}
