package com.mocan.crm.inventory;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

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
class InventoryApiTests {

	private static final String WAREHOUSES = "/api/v1/warehouses";
	private static final String INVENTORIES = "/api/v1/inventories";
	private static final String MOVEMENTS = "/api/v1/stock-movements";

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private JwtEncoder jwtEncoder;

	@Autowired
	private JwtProperties jwtProperties;

	private long admin;
	private long manager;
	private long sale;

	// Sofa Elba (biến thể xám) và bàn trà Aki
	private long elba;
	private long aki;
	private long warehouseA;
	private long warehouseB;

	@BeforeEach
	void setUp() {
		RestAssured.port = port;
		DatabaseCleaner.clean(jdbcTemplate);

		admin = insertUser("admin@mocan.vn", "Quản trị", "ADMIN");
		manager = insertUser("manager@mocan.vn", "Trưởng kho", "MANAGER");
		sale = insertUser("sale@mocan.vn", "Sale", "SALE");

		elba = insertVariant("Sofa góc Elba", "SOFA", "SF-ELBA-XAM", "Xám, 2m4");
		aki = insertVariant("Bàn trà Aki", "TABLE", "BT-AKI", "Gỗ sồi, 80cm");
		warehouseA = insertWarehouse("Q1", "Showroom Quận 1");
		warehouseB = insertWarehouse("KHO", "Kho tổng");
	}

	@Test
	void shouldManageWarehouses_onlyAsAdmin() {
		Response created = as(admin, "ADMIN")
				.body(Map.of("code", " q7-showroom ", "name", "Showroom Quận 7", "address", "12 Nguyễn Thị Thập"))
				.when().post(WAREHOUSES);
		created.then().statusCode(201)
				.body("code", equalTo("Q7-SHOWROOM"))
				.body("active", equalTo(true));
		long id = created.jsonPath().getLong("id");

		as(admin, "ADMIN").body(Map.of("code", "q1", "name", "Trùng mã"))
				.when().post(WAREHOUSES)
				.then().statusCode(409).body("code", equalTo("WAREHOUSE_CODE_EXISTS"));
		as(manager, "MANAGER").body(Map.of("code", "Q9", "name", "Kho Q9"))
				.when().post(WAREHOUSES).then().statusCode(403);

		as(admin, "ADMIN").body(Map.of("code", "Q7-SHOWROOM", "name", "Showroom Phú Mỹ Hưng"))
				.when().put(WAREHOUSES + "/" + id)
				.then().statusCode(200).body("name", equalTo("Showroom Phú Mỹ Hưng"));

		as(sale, "SALE").when().get(WAREHOUSES)
				.then().statusCode(200)
				.body("totalElements", equalTo(3))
				.body("content.code", equalTo(List.of("KHO", "Q1", "Q7-SHOWROOM")));
	}

	@Test
	void shouldReceiveAndIssue_andRecordStockCard() {
		as(manager, "MANAGER").body(movement(warehouseA, elba, 10, "Nhập lô tháng 12"))
				.when().post(MOVEMENTS + "/receipts")
				.then().statusCode(201)
				.body("type", equalTo("RECEIPT"))
				.body("quantity", equalTo(10))
				.body("onHandAfter", equalTo(10))
				.body("sku", equalTo("SF-ELBA-XAM"))
				.body("warehouseName", equalTo("Showroom Quận 1"))
				.body("createdByName", equalTo("Trưởng kho"));

		as(manager, "MANAGER").body(movement(warehouseA, elba, 3, "Trầy mặt, trả nhà cung cấp"))
				.when().post(MOVEMENTS + "/issues")
				.then().statusCode(201)
				.body("type", equalTo("ISSUE"))
				.body("quantity", equalTo(-3))
				.body("onHandAfter", equalTo(7));

		as(sale, "SALE").queryParam("warehouseId", warehouseA).when().get(INVENTORIES)
				.then().statusCode(200)
				.body("totalElements", equalTo(1))
				.body("content[0].productName", equalTo("Sofa góc Elba"))
				.body("content[0].variantName", equalTo("Xám, 2m4"))
				.body("content[0].onHand", equalTo(7))
				.body("content[0].reserved", equalTo(0))
				.body("content[0].available", equalTo(7));

		as(manager, "MANAGER").queryParam("warehouseId", warehouseA).queryParam("variantId", elba)
				.when().get(MOVEMENTS)
				.then().statusCode(200)
				.body("content.type", equalTo(List.of("ISSUE", "RECEIPT")))
				.body("content.onHandAfter", equalTo(List.of(7, 10)));

		as(sale, "SALE").body(movement(warehouseA, elba, 1, null))
				.when().post(MOVEMENTS + "/receipts").then().statusCode(403);
		as(sale, "SALE").when().get(MOVEMENTS).then().statusCode(403);
	}

	@Test
	void shouldRejectIssue_whenNotEnoughAvailable() {
		receive(warehouseA, elba, 2);

		as(manager, "MANAGER").body(movement(warehouseA, elba, 3, "Xuất mẫu"))
				.when().post(MOVEMENTS + "/issues")
				.then().statusCode(409).body("code", equalTo("INVENTORY_INSUFFICIENT"));
		// Kho chưa từng có hàng này
		as(manager, "MANAGER").body(movement(warehouseB, elba, 1, "Xuất mẫu"))
				.when().post(MOVEMENTS + "/issues")
				.then().statusCode(409).body("code", equalTo("INVENTORY_INSUFFICIENT"));

		assertThat(onHand(warehouseA, elba)).isEqualTo(2);
		assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM stock_movements", Long.class)).isEqualTo(1);
	}

	@Test
	void shouldAdjustToCountedQuantity() {
		receive(warehouseA, elba, 10);

		as(manager, "MANAGER").body(adjustment(warehouseA, elba, 8, "Kiểm kê cuối tháng"))
				.when().post(MOVEMENTS + "/adjustments")
				.then().statusCode(201)
				.body("type", equalTo("ADJUSTMENT"))
				.body("quantity", equalTo(-2))
				.body("onHandAfter", equalTo(8));
		as(manager, "MANAGER").body(adjustment(warehouseA, elba, 8, "Kiểm kê lại"))
				.when().post(MOVEMENTS + "/adjustments")
				.then().statusCode(422).body("code", equalTo("INVENTORY_NO_CHANGE"));
		// Kho chưa có dòng tồn: kiểm kê thấy hàng thì ghi tăng
		as(manager, "MANAGER").body(adjustment(warehouseB, elba, 5, "Phát hiện hàng chưa nhập"))
				.when().post(MOVEMENTS + "/adjustments")
				.then().statusCode(201).body("quantity", equalTo(5)).body("onHandAfter", equalTo(5));
	}

	@Test
	void shouldTransferBetweenWarehouses() {
		receive(warehouseA, elba, 5);

		as(manager, "MANAGER").body(transfer(warehouseA, warehouseB, elba, 2))
				.when().post(MOVEMENTS + "/transfers")
				.then().statusCode(201)
				.body("type", equalTo(List.of("TRANSFER_OUT", "TRANSFER_IN")))
				.body("warehouseId", equalTo(List.of((int) warehouseA, (int) warehouseB)))
				.body("quantity", equalTo(List.of(-2, 2)))
				.body("onHandAfter", equalTo(List.of(3, 2)));

		as(manager, "MANAGER").body(transfer(warehouseA, warehouseB, elba, 4))
				.when().post(MOVEMENTS + "/transfers")
				.then().statusCode(409).body("code", equalTo("INVENTORY_INSUFFICIENT"));
		as(manager, "MANAGER").body(transfer(warehouseA, warehouseA, elba, 1))
				.when().post(MOVEMENTS + "/transfers")
				.then().statusCode(422).body("code", equalTo("SAME_WAREHOUSE"));

		// Chuyển thất bại không để lại nửa giao dịch
		assertThat(onHand(warehouseA, elba)).isEqualTo(3);
		assertThat(onHand(warehouseB, elba)).isEqualTo(2);
		as(sale, "SALE").queryParam("variantId", elba).when().get(INVENTORIES)
				.then().body("totalElements", equalTo(2));
	}

	@Test
	void shouldReverseMovementOnlyOnce() {
		long receipt = receive(warehouseA, elba, 10);
		long issue = as(manager, "MANAGER").body(movement(warehouseA, elba, 4, "Xuất trưng bày"))
				.when().post(MOVEMENTS + "/issues").jsonPath().getLong("id");

		// Đảo phiếu nhập 10 cần trừ 10 nhưng chỉ còn 6
		as(manager, "MANAGER").body(Map.of()).when().post(MOVEMENTS + "/" + receipt + "/reverse")
				.then().statusCode(409).body("code", equalTo("INVENTORY_INSUFFICIENT"));

		Response reversal = as(manager, "MANAGER").body(Map.of("note", "Xuất nhầm"))
				.when().post(MOVEMENTS + "/" + issue + "/reverse");
		reversal.then().statusCode(201)
				.body("type", equalTo("REVERSAL"))
				.body("quantity", equalTo(4))
				.body("onHandAfter", equalTo(10))
				.body("reversalOfId", equalTo((int) issue));

		as(manager, "MANAGER").body(Map.of()).when().post(MOVEMENTS + "/" + issue + "/reverse")
				.then().statusCode(409).body("code", equalTo("MOVEMENT_ALREADY_REVERSED"));
		as(manager, "MANAGER").body(Map.of())
				.when().post(MOVEMENTS + "/" + reversal.jsonPath().getLong("id") + "/reverse")
				.then().statusCode(409).body("code", equalTo("MOVEMENT_NOT_REVERSIBLE"));
	}

	@Test
	void shouldNotReverseTransferLegs() {
		receive(warehouseA, elba, 5);
		long out = as(manager, "MANAGER").body(transfer(warehouseA, warehouseB, elba, 2))
				.when().post(MOVEMENTS + "/transfers").jsonPath().getLong("[0].id");

		as(manager, "MANAGER").body(Map.of()).when().post(MOVEMENTS + "/" + out + "/reverse")
				.then().statusCode(409).body("code", equalTo("MOVEMENT_NOT_REVERSIBLE"));
	}

	@Test
	void shouldBlockInactiveWarehouse_andNotDeactivateOneWithStock() {
		receive(warehouseA, elba, 1);

		as(admin, "ADMIN").when().post(WAREHOUSES + "/" + warehouseA + "/deactivate")
				.then().statusCode(409).body("code", equalTo("WAREHOUSE_NOT_EMPTY"));

		as(manager, "MANAGER").body(movement(warehouseA, elba, 1, "Bán thanh lý"))
				.when().post(MOVEMENTS + "/issues").then().statusCode(201);
		as(admin, "ADMIN").when().post(WAREHOUSES + "/" + warehouseA + "/deactivate")
				.then().statusCode(200).body("active", equalTo(false));

		as(manager, "MANAGER").body(movement(warehouseA, elba, 1, null))
				.when().post(MOVEMENTS + "/receipts")
				.then().statusCode(422).body("code", equalTo("WAREHOUSE_INACTIVE"));

		as(admin, "ADMIN").when().post(WAREHOUSES + "/" + warehouseA + "/activate")
				.then().statusCode(200).body("active", equalTo(true));
	}

	@Test
	void shouldRejectUnknownOrDeletedVariant() {
		as(manager, "MANAGER").body(movement(warehouseA, 999, 1, null))
				.when().post(MOVEMENTS + "/receipts")
				.then().statusCode(422).body("code", equalTo("INVALID_VARIANT"));

		jdbcTemplate.update("UPDATE product_variants SET deleted_at = now() WHERE id = ?", aki);
		as(manager, "MANAGER").body(movement(warehouseA, aki, 1, null))
				.when().post(MOVEMENTS + "/receipts")
				.then().statusCode(422).body("code", equalTo("INVALID_VARIANT"));
	}

	@Test
	void shouldSearchInventoryBySkuOrProductName() {
		receive(warehouseA, elba, 3);
		receive(warehouseA, aki, 4);

		as(sale, "SALE").queryParam("q", "elba").when().get(INVENTORIES)
				.then().statusCode(200).body("content.sku", equalTo(List.of("SF-ELBA-XAM")));
		as(sale, "SALE").queryParam("q", "bt-ak").when().get(INVENTORIES)
				.then().body("content.sku", equalTo(List.of("BT-AKI")));
		as(sale, "SALE").queryParam("q", "không có").when().get(INVENTORIES)
				.then().body("totalElements", equalTo(0));
	}

	@Test
	void shouldValidateInput() {
		as(manager, "MANAGER").body(movement(warehouseA, elba, 0, null))
				.when().post(MOVEMENTS + "/receipts")
				.then().statusCode(400).body("errors.field", hasItem("quantity"));
		// Xuất kho và kiểm kê phải ghi lý do
		as(manager, "MANAGER").body(movement(warehouseA, elba, 1, null))
				.when().post(MOVEMENTS + "/issues")
				.then().statusCode(400).body("errors.field", hasItem("note"));
		as(manager, "MANAGER").body(adjustment(warehouseA, elba, -1, "Âm"))
				.when().post(MOVEMENTS + "/adjustments")
				.then().statusCode(400).body("errors.field", hasItem("countedQuantity"));
	}

	private long insertUser(String email, String fullName, String role) {
		return jdbcTemplate.queryForObject(
				"INSERT INTO users (email, password_hash, full_name, role) VALUES (?, 'x', ?, ?) RETURNING id",
				Long.class, email, fullName, role);
	}

	private long insertVariant(String productName, String category, String sku, String variantName) {
		Long productId = jdbcTemplate.queryForObject(
				"INSERT INTO products (name, category) VALUES (?, ?) RETURNING id", Long.class, productName, category);
		return jdbcTemplate.queryForObject(
				"INSERT INTO product_variants (product_id, sku, name, price) VALUES (?, ?, ?, 1000000) RETURNING id",
				Long.class, productId, sku, variantName);
	}

	private long insertWarehouse(String code, String name) {
		return jdbcTemplate.queryForObject("INSERT INTO warehouses (code, name) VALUES (?, ?) RETURNING id",
				Long.class, code, name);
	}

	private int onHand(long warehouseId, long variantId) {
		return jdbcTemplate.queryForObject(
				"SELECT on_hand FROM inventories WHERE warehouse_id = ? AND variant_id = ?", Integer.class,
				warehouseId, variantId);
	}

	private RequestSpecification as(long userId, String role) {
		return given().auth().oauth2(TestTokens.accessToken(jwtEncoder, jwtProperties, userId, role))
				.contentType(ContentType.JSON);
	}

	private long receive(long warehouseId, long variantId, int quantity) {
		Response response = as(manager, "MANAGER").body(movement(warehouseId, variantId, quantity, null))
				.when().post(MOVEMENTS + "/receipts");
		response.then().statusCode(201);
		return response.jsonPath().getLong("id");
	}

	private static Map<String, Object> movement(long warehouseId, long variantId, int quantity, String note) {
		Map<String, Object> body = new HashMap<>();
		body.put("warehouseId", warehouseId);
		body.put("variantId", variantId);
		body.put("quantity", quantity);
		body.put("note", note);
		return body;
	}

	private static Map<String, Object> adjustment(long warehouseId, long variantId, int counted, String note) {
		return Map.of("warehouseId", warehouseId, "variantId", variantId, "countedQuantity", counted, "note", note);
	}

	private static Map<String, Object> transfer(long from, long to, long variantId, int quantity) {
		return Map.of("fromWarehouseId", from, "toWarehouseId", to, "variantId", variantId, "quantity", quantity);
	}

}
