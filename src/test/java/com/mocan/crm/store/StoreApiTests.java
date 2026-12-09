package com.mocan.crm.store;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

import java.util.HashMap;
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
class StoreApiTests {

	private static final String STORES = "/api/v1/stores";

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

	@BeforeEach
	void setUp() {
		RestAssured.port = port;
		DatabaseCleaner.clean(jdbcTemplate);
		admin = insertUser("admin@mocan.vn", "ADMIN");
		manager = insertUser("manager@mocan.vn", "MANAGER");
		sale = insertUser("sale@mocan.vn", "SALE");
	}

	@Test
	void shouldManageStores_onlyAsAdmin_andListThemForEveryone() {
		Map<String, Object> body = store(" hcm-q7 ", "Showroom Quận 7");
		body.put("address", "101 Tôn Dật Tiên, Quận 7");
		body.put("phone", "028 3456 7890");
		body.put("openingHours", "8:30 - 21:00");
		Response created = as(admin, "ADMIN").body(body).when().post(STORES);
		created.then().statusCode(201)
				.body("code", equalTo("HCM-Q7"))
				.body("phone", equalTo("028 3456 7890"))
				.body("active", equalTo(true));
		long id = created.jsonPath().getLong("id");

		as(admin, "ADMIN").body(store("hcm-q7", "Trùng mã")).when().post(STORES)
				.then().statusCode(409).body("code", equalTo("STORE_CODE_EXISTS"));
		as(manager, "MANAGER").body(store("HN", "Hà Nội")).when().post(STORES).then().statusCode(403);
		Map<String, Object> badPhone = store("HN", "Hà Nội");
		badPhone.put("phone", "gọi Zalo");
		as(admin, "ADMIN").body(badPhone).when().post(STORES)
				.then().statusCode(400).body("code", equalTo("VALIDATION_FAILED"));

		as(admin, "ADMIN").body(store("HCM-Q7", "Showroom Phú Mỹ Hưng")).when().put(STORES + "/" + id)
				.then().statusCode(200)
				.body("name", equalTo("Showroom Phú Mỹ Hưng"))
				// Sửa mà bỏ trống thì xóa giá trị cũ
				.body("address", nullValue());

		as(sale, "SALE").when().get(STORES).then().statusCode(200)
				.body("content.name", contains("Chi nhánh chính", "Showroom Phú Mỹ Hưng"));
		as(sale, "SALE").when().get(STORES + "/999").then().statusCode(404).body("code", equalTo("STORE_NOT_FOUND"));

		as(manager, "MANAGER").when().post(STORES + "/" + id + "/deactivate").then().statusCode(403);
		as(admin, "ADMIN").when().post(STORES + "/" + id + "/deactivate")
				.then().statusCode(200).body("active", equalTo(false));
		as(sale, "SALE").when().get(STORES + "?active=true").then().body("content.code", contains("MAIN"));
		as(admin, "ADMIN").when().post(STORES + "/" + id + "/activate")
				.then().statusCode(200).body("active", equalTo(true));
	}

	@Test
	void shouldRequireActiveStoreForTeams_butKeepAClosedStoreWhenEditingOtherFields() {
		long closing = createStore("Q3", "Showroom Quận 3");
		long team = as(admin, "ADMIN").body(team("Nhóm Quận 3", closing)).when().post("/api/v1/teams")
				.then().statusCode(201)
				.body("storeId", equalTo((int) closing))
				.body("storeName", equalTo("Showroom Quận 3"))
				.extract().jsonPath().getLong("id");

		as(admin, "ADMIN").when().post(STORES + "/" + closing + "/deactivate").then().statusCode(200);

		as(admin, "ADMIN").body(team("Nhóm mới", closing)).when().post("/api/v1/teams")
				.then().statusCode(422).body("code", equalTo("INVALID_STORE"));
		as(admin, "ADMIN").body(team("Nhóm mới", 999L)).when().post("/api/v1/teams")
				.then().statusCode(422).body("code", equalTo("INVALID_STORE"));
		Map<String, Object> noStore = team("Nhóm mới", null);
		as(admin, "ADMIN").body(noStore).when().post("/api/v1/teams")
				.then().statusCode(400).body("code", equalTo("VALIDATION_FAILED"));
		// Đổi tên nhóm vẫn được dù chi nhánh của nhóm đã ngừng
		as(admin, "ADMIN").body(team("Nhóm Quận 3 cũ", closing)).when().put("/api/v1/teams/" + team)
				.then().statusCode(200).body("name", equalTo("Nhóm Quận 3 cũ"));
	}

	@Test
	void shouldLinkWarehousesToStores_allowingCentralWarehouses() {
		long q7 = createStore("Q7", "Showroom Quận 7");
		Map<String, Object> central = new HashMap<>(Map.of("code", "KHO-TONG", "name", "Kho tổng Bình Dương"));
		as(admin, "ADMIN").body(central).when().post("/api/v1/warehouses")
				.then().statusCode(201).body("storeId", nullValue()).body("storeName", nullValue());
		Map<String, Object> showroom = new HashMap<>(Map.of("code", "Q7", "name", "Kho showroom Quận 7"));
		showroom.put("storeId", q7);
		as(admin, "ADMIN").body(showroom).when().post("/api/v1/warehouses")
				.then().statusCode(201).body("storeName", equalTo("Showroom Quận 7"));

		as(sale, "SALE").when().get("/api/v1/warehouses").then().statusCode(200)
				.body("content.code", contains("KHO-TONG", "Q7"))
				.body("content.storeName", contains(null, "Showroom Quận 7"));
		as(sale, "SALE").when().get("/api/v1/warehouses?storeId=" + q7).then()
				.body("content.code", contains("Q7"));
	}

	private long createStore(String code, String name) {
		return as(admin, "ADMIN").body(store(code, name)).when().post(STORES)
				.then().statusCode(201).extract().jsonPath().getLong("id");
	}

	private long insertUser(String email, String role) {
		return jdbcTemplate.queryForObject(
				"INSERT INTO users (email, password_hash, full_name, role) VALUES (?, 'x', ?, ?) RETURNING id",
				Long.class, email, email, role);
	}

	private RequestSpecification as(long userId, String role) {
		return given().auth().oauth2(TestTokens.accessToken(jwtEncoder, jwtProperties, userId, role))
				.contentType(ContentType.JSON);
	}

	private static Map<String, Object> store(String code, String name) {
		Map<String, Object> body = new HashMap<>();
		body.put("code", code);
		body.put("name", name);
		return body;
	}

	private static Map<String, Object> team(String name, Long storeId) {
		Map<String, Object> body = new HashMap<>();
		body.put("name", name);
		body.put("storeId", storeId);
		return body;
	}

}
