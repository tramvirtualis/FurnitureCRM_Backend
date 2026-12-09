package com.mocan.crm.order;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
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
class OrderApiTests {

	private static final String ORDERS = "/api/v1/orders";

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private JwtEncoder jwtEncoder;

	@Autowired
	private JwtProperties jwtProperties;

	// Nhóm A: managerA quản lý saleA1. saleB thuộc nhóm khác.
	private long admin;
	private long managerA;
	private long saleA1;
	private long saleB;
	private long designer;

	private long customerA1;
	private long customerB;

	// Sofa 12.500.000, có 3 chiếc ở Q1. Bàn trà 3.200.000, có 5 chiếc ở kho tổng.
	private long sofaProduct;
	private long sofa;
	private long table;
	private long showroom;
	private long mainWarehouse;

	@BeforeEach
	void setUp() {
		RestAssured.port = port;
		DatabaseCleaner.clean(jdbcTemplate);

		admin = insertUser("admin@mocan.vn", "Quản trị", "ADMIN");
		managerA = insertUser("manager.a@mocan.vn", "Trưởng nhóm A", "MANAGER");
		saleA1 = insertUser("sale.a1@mocan.vn", "Sale A1", "SALE");
		saleB = insertUser("sale.b@mocan.vn", "Sale B", "SALE");
		designer = insertUser("designer@mocan.vn", "Thiết kế", "DESIGNER");
		long teamA = jdbcTemplate.queryForObject(
				"INSERT INTO teams (name, manager_id, store_id) VALUES ('Nhóm A', ?, 1) RETURNING id", Long.class, managerA);
		jdbcTemplate.update("UPDATE users SET team_id = ? WHERE id IN (?, ?)", teamA, managerA, saleA1);

		customerA1 = insertCustomer("Nguyễn Thị Lan", "0911000001", saleA1);
		customerB = insertCustomer("Trần Văn Bình", "0911000002", saleB);

		sofaProduct = insertProduct("Sofa góc Elba", "SOFA");
		sofa = insertVariant(sofaProduct, "SF-ELBA-XAM", "Xám, 2m4", 12_500_000);
		table = insertVariant(insertProduct("Bàn trà Aki", "TABLE"), "BT-AKI", "Gỗ sồi, 80cm", 3_200_000);
		showroom = insertWarehouse("Q1", "Showroom Quận 1");
		mainWarehouse = insertWarehouse("KHO", "Kho tổng");
		setStock(showroom, sofa, 3);
		setStock(mainWarehouse, table, 5);
	}

	@Test
	void shouldCreateDraft_withSnapshotPricesAndBackendTotals() {
		Map<String, Object> body = order(customerA1, 200_000,
				line(sofa, showroom, 2, 500_000), line(table, mainWarehouse, 1, 0));

		Response created = as(saleA1, "SALE").body(body).when().post(ORDERS);
		created.then().statusCode(201)
				.body("status", equalTo("DRAFT"))
				.body("code", equalTo("DH000001"))
				.body("customerName", equalTo("Nguyễn Thị Lan"))
				.body("ownerId", equalTo((int) saleA1))
				.body("lines", hasSize(2))
				.body("lines[0].sku", equalTo("SF-ELBA-XAM"))
				.body("lines[0].productName", equalTo("Sofa góc Elba"))
				.body("lines[0].warehouseName", equalTo("Showroom Quận 1"))
				.body("lines[0].unitPrice", equalTo(12_500_000))
				.body("lines[0].lineTotal", equalTo(24_500_000))
				.body("subtotal", equalTo(27_700_000))
				.body("discount", equalTo(200_000))
				.body("total", equalTo(27_500_000));
		long id = created.jsonPath().getLong("id");

		// Đổi giá, tên sản phẩm sau khi đặt không làm đổi đơn
		jdbcTemplate.update("UPDATE product_variants SET price = 99 WHERE id = ?", sofa);
		jdbcTemplate.update("UPDATE products SET name = 'Tên mới' WHERE id = ?", sofaProduct);
		as(saleA1, "SALE").when().get(ORDERS + "/" + id)
				.then().statusCode(200)
				.body("lines[0].unitPrice", equalTo(12_500_000))
				.body("lines[0].productName", equalTo("Sofa góc Elba"))
				.body("total", equalTo(27_500_000));
	}

	@Test
	void shouldTakeStoreFromOwnersTeam_keepItOnEdit_andFilterByStore() {
		long id = create(saleA1, "SALE", order(customerA1, 0, line(table, mainWarehouse, 1, 0)));
		as(saleA1, "SALE").when().get(ORDERS + "/" + id).then()
				.body("storeId", equalTo((int) DatabaseCleaner.MAIN_STORE_ID))
				.body("storeName", equalTo("Chi nhánh chính"));

		long hanoi = insertStore("HN", "Chi nhánh Hà Nội", true);
		long closed = insertStore("OLD", "Chi nhánh đã đóng", false);
		Map<String, Object> body = order(customerA1, 0, line(table, mainWarehouse, 1, 0));
		body.put("storeId", closed);
		as(saleA1, "SALE").body(body).when().put(ORDERS + "/" + id)
				.then().statusCode(422).body("code", equalTo("INVALID_STORE"));
		body.put("storeId", hanoi);
		as(saleA1, "SALE").body(body).when().put(ORDERS + "/" + id)
				.then().statusCode(200).body("storeName", equalTo("Chi nhánh Hà Nội"));
		// Không gửi chi nhánh khi sửa thì giữ chi nhánh đang có
		body.remove("storeId");
		as(saleA1, "SALE").body(body).when().put(ORDERS + "/" + id)
				.then().statusCode(200).body("storeId", equalTo((int) hanoi));

		as(saleA1, "SALE").when().get(ORDERS + "?storeId=" + hanoi)
				.then().body("content.id", contains((int) id))
				.body("content[0].storeName", equalTo("Chi nhánh Hà Nội"));
		as(saleA1, "SALE").when().get(ORDERS + "?storeId=" + DatabaseCleaner.MAIN_STORE_ID)
				.then().body("totalElements", equalTo(0));
	}

	@Test
	void shouldScopeOrdersLikeCustomers() {
		long ofSaleA1 = create(saleA1, "SALE", order(customerA1, 0, line(table, mainWarehouse, 1, 0)));
		// Sale B chưa thuộc nhóm nào nên không suy ra được chi nhánh, phải chọn
		Map<String, Object> ofB = order(customerB, 0, line(table, mainWarehouse, 1, 0));
		as(saleB, "SALE").body(ofB).when().post(ORDERS)
				.then().statusCode(422).body("code", equalTo("STORE_REQUIRED"));
		ofB.put("storeId", DatabaseCleaner.MAIN_STORE_ID);
		long ofSaleB = create(saleB, "SALE", ofB);

		List<Integer> visibleToSale = as(saleA1, "SALE").when().get(ORDERS)
				.then().statusCode(200).extract().path("content.id");
		assertThat(visibleToSale).containsExactly((int) ofSaleA1);
		as(saleA1, "SALE").when().get(ORDERS + "/" + ofSaleB)
				.then().statusCode(404).body("code", equalTo("ORDER_NOT_FOUND"));

		List<Integer> visibleToManager = as(managerA, "MANAGER").when().get(ORDERS)
				.then().extract().path("content.id");
		assertThat(visibleToManager).containsExactly((int) ofSaleA1);

		as(admin, "ADMIN").queryParam("customerId", customerB).when().get(ORDERS)
				.then().body("content.id", equalTo(List.of((int) ofSaleB)))
				.body("content[0].customerName", equalTo("Trần Văn Bình"))
				.body("content[0].total", equalTo(3_200_000));
		as(designer, "DESIGNER").when().get(ORDERS).then().statusCode(403);
	}

	@Test
	void shouldRejectInvalidOrders() {
		// Khách của sale khác thì sale không thấy, không đặt được
		as(saleA1, "SALE").body(order(customerB, 0, line(table, mainWarehouse, 1, 0)))
				.when().post(ORDERS)
				.then().statusCode(422).body("code", equalTo("INVALID_CUSTOMER"));
		as(saleA1, "SALE").body(order(customerA1, 0, line(table, mainWarehouse, 1, 0), line(table, mainWarehouse, 2, 0)))
				.when().post(ORDERS)
				.then().statusCode(422).body("code", equalTo("DUPLICATE_ORDER_LINE"));
		as(saleA1, "SALE").body(order(customerA1, 0, line(table, mainWarehouse, 1, 3_200_001)))
				.when().post(ORDERS)
				.then().statusCode(422).body("code", equalTo("INVALID_DISCOUNT"));
		as(saleA1, "SALE").body(order(customerA1, 3_200_001, line(table, mainWarehouse, 1, 0)))
				.when().post(ORDERS)
				.then().statusCode(422).body("code", equalTo("INVALID_DISCOUNT"));
		as(saleA1, "SALE").body(order(customerA1, 0, line(999, mainWarehouse, 1, 0)))
				.when().post(ORDERS)
				.then().statusCode(422).body("code", equalTo("INVALID_VARIANT"));
		jdbcTemplate.update("UPDATE warehouses SET active = false WHERE id = ?", showroom);
		as(saleA1, "SALE").body(order(customerA1, 0, line(sofa, showroom, 1, 0)))
				.when().post(ORDERS)
				.then().statusCode(422).body("code", equalTo("INVALID_WAREHOUSE"));
		as(saleA1, "SALE").body(order(customerA1, 0))
				.when().post(ORDERS)
				.then().statusCode(400).body("errors.field", hasItem("lines"));

		assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM orders", Long.class)).isZero();
	}

	@Test
	void shouldUpdateDraft_replacingLinesAndRecomputingTotals() {
		long id = create(saleA1, "SALE", order(customerA1, 0, line(sofa, showroom, 1, 0)));

		as(saleA1, "SALE").body(order(customerA1, 100_000, line(table, mainWarehouse, 2, 0)))
				.when().put(ORDERS + "/" + id)
				.then().statusCode(200)
				.body("lines.sku", equalTo(List.of("BT-AKI")))
				.body("subtotal", equalTo(6_400_000))
				.body("total", equalTo(6_300_000));
	}

	@Test
	void shouldConfirmReservingStock_andNameTheShortLine() {
		long first = create(saleA1, "SALE", order(customerA1, 0, line(sofa, showroom, 2, 0)));
		long second = create(saleA1, "SALE", order(customerA1, 0, line(table, mainWarehouse, 1, 0),
				line(sofa, showroom, 2, 0)));

		as(saleA1, "SALE").when().post(ORDERS + "/" + first + "/confirm")
				.then().statusCode(200)
				.body("status", equalTo("CONFIRMED"))
				.body("confirmedAt", notNullValue());
		assertThat(reserved(showroom, sofa)).isEqualTo(2);

		// Chỉ còn 1 sofa có thể bán: cả đơn không được xác nhận, dòng bàn trà cũng không giữ hàng
		as(saleA1, "SALE").when().post(ORDERS + "/" + second + "/confirm")
				.then().statusCode(409)
				.body("code", equalTo("INVENTORY_INSUFFICIENT"))
				.body("detail", containsString("SF-ELBA-XAM"));
		assertThat(reserved(mainWarehouse, table)).isZero();
		as(saleA1, "SALE").when().get(ORDERS + "/" + second).then().body("status", equalTo("DRAFT"));

		as(saleA1, "SALE").when().post(ORDERS + "/" + first + "/confirm")
				.then().statusCode(409).body("code", equalTo("ORDER_INVALID_STATUS"));
		as(saleA1, "SALE").body(order(customerA1, 0, line(sofa, showroom, 1, 0)))
				.when().put(ORDERS + "/" + first)
				.then().statusCode(409).body("code", equalTo("ORDER_NOT_EDITABLE"));
	}

	@Test
	void shouldDeliver_issuingReservedStockOnce() {
		long id = create(saleA1, "SALE", order(customerA1, 0, line(sofa, showroom, 2, 0)));

		as(saleA1, "SALE").when().post(ORDERS + "/" + id + "/deliver")
				.then().statusCode(409).body("code", equalTo("ORDER_INVALID_STATUS"));
		as(saleA1, "SALE").when().post(ORDERS + "/" + id + "/confirm").then().statusCode(200);
		as(saleA1, "SALE").when().post(ORDERS + "/" + id + "/deliver")
				.then().statusCode(200)
				.body("status", equalTo("DELIVERED"))
				.body("deliveredAt", notNullValue());

		assertThat(onHand(showroom, sofa)).isEqualTo(1);
		assertThat(reserved(showroom, sofa)).isZero();
		Map<String, Object> movement = jdbcTemplate.queryForMap(
				"SELECT type, quantity, on_hand_after, source_type, source_id FROM stock_movements");
		assertThat(movement).containsEntry("type", "SALE").containsEntry("quantity", -2)
				.containsEntry("on_hand_after", 1).containsEntry("source_type", "ORDER")
				.containsEntry("source_id", id);

		as(saleA1, "SALE").when().post(ORDERS + "/" + id + "/deliver")
				.then().statusCode(409).body("code", equalTo("ORDER_INVALID_STATUS"));
		as(saleA1, "SALE").body(Map.of("reason", "Khách đổi ý")).when().post(ORDERS + "/" + id + "/cancel")
				.then().statusCode(409).body("code", equalTo("ORDER_INVALID_STATUS"));
	}

	@Test
	void shouldCancel_releasingReservedStock() {
		long confirmed = create(saleA1, "SALE", order(customerA1, 0, line(sofa, showroom, 2, 0)));
		as(saleA1, "SALE").when().post(ORDERS + "/" + confirmed + "/confirm").then().statusCode(200);

		as(saleA1, "SALE").body(Map.of()).when().post(ORDERS + "/" + confirmed + "/cancel")
				.then().statusCode(400).body("errors.field", hasItem("reason"));
		as(saleA1, "SALE").body(Map.of("reason", "Khách đổi ý")).when().post(ORDERS + "/" + confirmed + "/cancel")
				.then().statusCode(200)
				.body("status", equalTo("CANCELLED"))
				.body("cancelReason", equalTo("Khách đổi ý"));
		assertThat(reserved(showroom, sofa)).isZero();
		assertThat(onHand(showroom, sofa)).isEqualTo(3);

		long draft = create(saleA1, "SALE", order(customerA1, 0, line(table, mainWarehouse, 1, 0)));
		as(saleA1, "SALE").body(Map.of("reason", "Tạo nhầm")).when().post(ORDERS + "/" + draft + "/cancel")
				.then().statusCode(200).body("status", equalTo("CANCELLED"));

		as(admin, "ADMIN").queryParam("status", "CANCELLED").when().get(ORDERS)
				.then().body("totalElements", equalTo(2));
	}

	@Test
	void shouldBlockDeletingVariants_inOpenOrdersOrWithStock() {
		long lamp = insertProduct("Đèn Luna", "DECOR");
		insertVariant(lamp, "DE-LUNA", "Vàng", 1_200_000);
		long lampVariant = jdbcTemplate.queryForObject("SELECT id FROM product_variants WHERE sku = 'DE-LUNA'",
				Long.class);
		long draft = create(saleA1, "SALE", order(customerA1, 0, line(lampVariant, showroom, 1, 0)));

		as(admin, "ADMIN").when().delete("/api/v1/products/" + lamp)
				.then().statusCode(409).body("code", equalTo("VARIANT_IN_OPEN_ORDER"));
		as(admin, "ADMIN").when().delete("/api/v1/products/" + sofaProduct)
				.then().statusCode(409).body("code", equalTo("VARIANT_HAS_STOCK"));

		as(saleA1, "SALE").body(Map.of("reason", "Hết mẫu")).when().post(ORDERS + "/" + draft + "/cancel")
				.then().statusCode(200);
		as(admin, "ADMIN").when().delete("/api/v1/products/" + lamp).then().statusCode(204);
	}

	private long insertUser(String email, String fullName, String role) {
		return jdbcTemplate.queryForObject(
				"INSERT INTO users (email, password_hash, full_name, role) VALUES (?, 'x', ?, ?) RETURNING id",
				Long.class, email, fullName, role);
	}

	private long insertCustomer(String fullName, String phone, long ownerId) {
		return jdbcTemplate.queryForObject(
				"INSERT INTO customers (full_name, phone, source, owner_id) VALUES (?, ?, 'SHOWROOM', ?) RETURNING id",
				Long.class, fullName, phone, ownerId);
	}

	private long insertProduct(String name, String category) {
		return jdbcTemplate.queryForObject("INSERT INTO products (name, category) VALUES (?, ?) RETURNING id",
				Long.class, name, category);
	}

	private long insertVariant(long productId, String sku, String name, long price) {
		return jdbcTemplate.queryForObject(
				"INSERT INTO product_variants (product_id, sku, name, price) VALUES (?, ?, ?, ?) RETURNING id",
				Long.class, productId, sku, name, price);
	}

	private long insertWarehouse(String code, String name) {
		return jdbcTemplate.queryForObject("INSERT INTO warehouses (code, name) VALUES (?, ?) RETURNING id",
				Long.class, code, name);
	}

	private void setStock(long warehouseId, long variantId, int onHand) {
		jdbcTemplate.update("INSERT INTO inventories (warehouse_id, variant_id, on_hand) VALUES (?, ?, ?)",
				warehouseId, variantId, onHand);
	}

	private int onHand(long warehouseId, long variantId) {
		return stockColumn("on_hand", warehouseId, variantId);
	}

	private int reserved(long warehouseId, long variantId) {
		return stockColumn("reserved", warehouseId, variantId);
	}

	private int stockColumn(String column, long warehouseId, long variantId) {
		return jdbcTemplate.queryForObject("SELECT " + column
				+ " FROM inventories WHERE warehouse_id = ? AND variant_id = ?", Integer.class, warehouseId, variantId);
	}

	private RequestSpecification as(long userId, String role) {
		return given().auth().oauth2(TestTokens.accessToken(jwtEncoder, jwtProperties, userId, role))
				.contentType(ContentType.JSON);
	}

	private long create(long userId, String role, Map<String, Object> body) {
		Response response = as(userId, role).body(body).when().post(ORDERS);
		response.then().statusCode(201);
		return response.jsonPath().getLong("id");
	}

	@SafeVarargs
	private static Map<String, Object> order(long customerId, long discount, Map<String, Object>... lines) {
		Map<String, Object> body = new HashMap<>();
		body.put("customerId", customerId);
		body.put("discount", discount);
		body.put("lines", List.of(lines));
		return body;
	}

	private static Map<String, Object> line(long variantId, long warehouseId, int quantity, long discount) {
		return Map.of("variantId", variantId, "warehouseId", warehouseId, "quantity", quantity, "discount", discount);
	}

	private long insertStore(String code, String name, boolean active) {
		return jdbcTemplate.queryForObject("INSERT INTO stores (code, name, active) VALUES (?, ?, ?) RETURNING id",
				Long.class, code, name, active);
	}

}
