package com.mocan.crm.customer;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;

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
class CustomerApiTests {

	private static final String CUSTOMERS = "/api/v1/customers";

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private JwtEncoder jwtEncoder;

	@Autowired
	private JwtProperties jwtProperties;

	// Nhóm A: managerA quản lý saleA1, saleA2. Nhóm B: managerB quản lý saleB.
	private long admin;
	private long managerA;
	private long saleA1;
	private long saleA2;
	private long managerB;
	private long saleB;
	private long designer;

	@BeforeEach
	void setUp() {
		RestAssured.port = port;
		DatabaseCleaner.clean(jdbcTemplate);

		admin = insertUser("admin@mocan.vn", "Quản trị", "ADMIN");
		managerA = insertUser("manager.a@mocan.vn", "Trưởng nhóm A", "MANAGER");
		saleA1 = insertUser("sale.a1@mocan.vn", "Sale A1", "SALE");
		saleA2 = insertUser("sale.a2@mocan.vn", "Sale A2", "SALE");
		managerB = insertUser("manager.b@mocan.vn", "Trưởng nhóm B", "MANAGER");
		saleB = insertUser("sale.b@mocan.vn", "Sale B", "SALE");
		designer = insertUser("designer@mocan.vn", "Thiết kế", "DESIGNER");

		long teamA = insertTeam("Nhóm A", managerA);
		long teamB = insertTeam("Nhóm B", managerB);
		jdbcTemplate.update("UPDATE users SET team_id = ? WHERE id IN (?, ?, ?)", teamA, managerA, saleA1, saleA2);
		jdbcTemplate.update("UPDATE users SET team_id = ? WHERE id IN (?, ?)", teamB, managerB, saleB);
	}

	@Test
	void shouldCreateCustomerOwnedBySale_andNormalizePhone() {
		as(saleA1, "SALE").body(customer("Nguyễn Thị Lan", "+84 912 345 678", "FACEBOOK", null))
				.when().post(CUSTOMERS)
				.then().statusCode(201)
				.header("Location", endsWith(CUSTOMERS + "/1"))
				.body("phone", equalTo("0912345678"))
				.body("status", equalTo("LEAD"))
				.body("ownerId", equalTo((int) saleA1))
				.body("ownerName", equalTo("Sale A1"));
	}

	@Test
	void shouldListOnlyOwnCustomers_whenSale() {
		create(saleA1, "SALE", customer("Khách 1", "0911000001", "FACEBOOK", null));
		create(saleA1, "SALE", customer("Khách 2", "0911000002", "TIKTOK", null));
		long otherSalesCustomer = create(saleA2, "SALE", customer("Khách của A2", "0911000003", "WEBSITE", null));

		as(saleA1, "SALE").when().get(CUSTOMERS)
				.then().statusCode(200)
				.body("totalElements", equalTo(2))
				.body("content.ownerId", equalTo(List.of((int) saleA1, (int) saleA1)));

		as(saleA1, "SALE").when().get(CUSTOMERS + "/" + otherSalesCustomer)
				.then().statusCode(404).body("code", equalTo("CUSTOMER_NOT_FOUND"));
	}

	@Test
	void shouldListTeamAndUnassignedCustomers_whenManager() {
		long ofTeamA = create(saleA2, "SALE", customer("Khách nhóm A", "0911000001", "FACEBOOK", null));
		long unassigned = create(admin, "ADMIN", customer("Khách chưa chia", "0911000002", "WEBSITE", null));
		long ofTeamB = create(saleB, "SALE", customer("Khách nhóm B", "0911000003", "SHOWROOM", null));

		List<Integer> ids = as(managerA, "MANAGER").when().get(CUSTOMERS)
				.then().statusCode(200).extract().path("content.id");

		assertThat(ids).containsExactlyInAnyOrder((int) ofTeamA, (int) unassigned);
		as(managerA, "MANAGER").when().get(CUSTOMERS + "/" + ofTeamB).then().statusCode(404);
	}

	@Test
	void shouldFilterSearchAndPaginate_whenAdmin() {
		create(admin, "ADMIN", customer("Trần Văn Bình", "0911000001", "FACEBOOK", null));
		create(admin, "ADMIN", customer("Lê Thị Cúc", "0922000002", "FACEBOOK", null));
		create(admin, "ADMIN", customer("Phạm Minh Đức", "0933000003", "SHOWROOM", null));

		as(admin, "ADMIN").queryParam("source", "FACEBOOK").when().get(CUSTOMERS)
				.then().statusCode(200).body("totalElements", equalTo(2));
		as(admin, "ADMIN").queryParam("q", "thị cúc").when().get(CUSTOMERS)
				.then().body("content.fullName", equalTo(List.of("Lê Thị Cúc")));
		as(admin, "ADMIN").queryParam("q", "0933").when().get(CUSTOMERS)
				.then().body("content.fullName", equalTo(List.of("Phạm Minh Đức")));

		// Mới nhất trước, 2 dòng mỗi trang
		as(admin, "ADMIN").queryParam("size", 2).queryParam("page", 0).when().get(CUSTOMERS)
				.then().statusCode(200)
				.body("content", hasSize(2))
				.body("content[0].fullName", equalTo("Phạm Minh Đức"))
				.body("totalElements", equalTo(3))
				.body("totalPages", equalTo(2));
	}

	@Test
	void shouldReturn409_whenPhoneAlreadyUsedInAnotherFormat() {
		create(saleA1, "SALE", customer("Khách 1", "0912345678", "FACEBOOK", null));

		as(saleB, "SALE").body(customer("Khách trùng số", "+84 912.345.678", "TIKTOK", null))
				.when().post(CUSTOMERS)
				.then().statusCode(409).body("code", equalTo("CUSTOMER_PHONE_EXISTS"));
	}

	@Test
	void shouldSoftDelete_andAllowPhoneToBeReused() {
		long id = create(saleA1, "SALE", customer("Khách cũ", "0912345678", "FACEBOOK", null));

		as(managerA, "MANAGER").when().delete(CUSTOMERS + "/" + id).then().statusCode(204);

		as(managerA, "MANAGER").when().get(CUSTOMERS + "/" + id).then().statusCode(404);
		create(saleA1, "SALE", customer("Khách mới cùng số", "0912345678", "FACEBOOK", null));
		// Dòng cũ vẫn còn trong DB, chỉ được đánh dấu đã xóa
		Integer rows = jdbcTemplate.queryForObject("SELECT count(*) FROM customers WHERE phone = '0912345678'",
				Integer.class);
		assertThat(rows).isEqualTo(2);
	}

	@Test
	void shouldForbidSale_fromDeletingOrReassigningCustomer() {
		long id = create(saleA1, "SALE", customer("Khách 1", "0912345678", "FACEBOOK", null));

		as(saleA1, "SALE").when().delete(CUSTOMERS + "/" + id)
				.then().statusCode(403).body("code", equalTo("FORBIDDEN"));
		as(saleA1, "SALE").body(customer("Khách 1", "0912345678", "FACEBOOK", saleA2))
				.when().put(CUSTOMERS + "/" + id)
				.then().statusCode(403).body("code", equalTo("OWNER_CHANGE_NOT_ALLOWED"));
	}

	@Test
	void shouldLetSaleUpdateDetails_withoutSendingOwner() {
		long id = create(saleA1, "SALE", customer("Khách 1", "0912345678", "FACEBOOK", null));

		Map<String, Object> body = customer("Khách 1 (đã sửa)", "0912345678", "FACEBOOK", null);
		body.put("status", "CUSTOMER");
		as(saleA1, "SALE").body(body).when().put(CUSTOMERS + "/" + id)
				.then().statusCode(200)
				.body("fullName", equalTo("Khách 1 (đã sửa)"))
				.body("status", equalTo("CUSTOMER"))
				.body("ownerId", equalTo((int) saleA1));
	}

	@Test
	void shouldLetManagerReassignWithinTeam_butNotOutside() {
		long id = create(saleA1, "SALE", customer("Khách 1", "0912345678", "FACEBOOK", null));

		as(managerA, "MANAGER").body(customer("Khách 1", "0912345678", "FACEBOOK", saleA2))
				.when().put(CUSTOMERS + "/" + id)
				.then().statusCode(200).body("ownerId", equalTo((int) saleA2));

		as(managerA, "MANAGER").body(customer("Khách 1", "0912345678", "FACEBOOK", saleB))
				.when().put(CUSTOMERS + "/" + id)
				.then().statusCode(422).body("code", equalTo("INVALID_OWNER"));
	}

	@Test
	void shouldLetAdminCreateUnassignedCustomer() {
		as(admin, "ADMIN").body(customer("Khách chưa chia", "0912345678", "WEBSITE", null))
				.when().post(CUSTOMERS)
				.then().statusCode(201).body("ownerId", nullValue());
	}

	@Test
	void shouldReturn403_whenDesignerOpensCustomers() {
		as(designer, "DESIGNER").when().get(CUSTOMERS)
				.then().statusCode(403).body("code", equalTo("FORBIDDEN"));
	}

	@Test
	void shouldReturn400_whenRequestIsInvalid() {
		as(admin, "ADMIN").queryParam("size", 101).when().get(CUSTOMERS)
				.then().statusCode(400).body("code", equalTo("VALIDATION_FAILED"));
		as(admin, "ADMIN").body(customer("Khách", "12345", "FACEBOOK", null))
				.when().post(CUSTOMERS)
				.then().statusCode(400).body("code", equalTo("INVALID_PHONE"));
		as(admin, "ADMIN").body(customer("", "0912345678", null, null))
				.when().post(CUSTOMERS)
				.then().statusCode(400).body("code", equalTo("VALIDATION_FAILED"));
	}

	private long insertUser(String email, String fullName, String role) {
		Long id = jdbcTemplate.queryForObject(
				"INSERT INTO users (email, password_hash, full_name, role) VALUES (?, 'x', ?, ?) RETURNING id",
				Long.class, email, fullName, role);
		return id;
	}

	private long insertTeam(String name, long managerId) {
		Long id = jdbcTemplate.queryForObject("INSERT INTO teams (name, manager_id, store_id) VALUES (?, ?, 1) RETURNING id",
				Long.class, name, managerId);
		return id;
	}

	private RequestSpecification as(long userId, String role) {
		return given().auth().oauth2(TestTokens.accessToken(jwtEncoder, jwtProperties, userId, role))
				.contentType(ContentType.JSON);
	}

	private long create(long userId, String role, Map<String, Object> body) {
		Response response = as(userId, role).body(body).when().post(CUSTOMERS);
		response.then().statusCode(201);
		return response.jsonPath().getLong("id");
	}

	private static Map<String, Object> customer(String fullName, String phone, String source, Long ownerId) {
		Map<String, Object> body = new HashMap<>();
		body.put("fullName", fullName);
		body.put("phone", phone);
		body.put("source", source);
		body.put("ownerId", ownerId);
		return body;
	}

}
