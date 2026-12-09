package com.mocan.crm.customer;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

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
import io.restassured.specification.RequestSpecification;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class CustomerStatusHistoryTests {

	private static final String CUSTOMERS = "/api/v1/customers";

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private JwtEncoder jwtEncoder;

	@Autowired
	private JwtProperties jwtProperties;

	private long sale;

	@BeforeEach
	void setUp() {
		RestAssured.port = port;
		DatabaseCleaner.clean(jdbcTemplate);
		sale = jdbcTemplate.queryForObject(
				"INSERT INTO users (email, password_hash, full_name, role) VALUES ('sale@mocan.vn', 'x', 'Sale', 'SALE') RETURNING id",
				Long.class);
	}

	@Test
	void shouldRecordStatusWhenCreated_andEveryChangeAfterward() {
		long id = as(sale).body(customer("LEAD")).when().post(CUSTOMERS)
				.then().statusCode(201).extract().jsonPath().getLong("id");

		// Sửa thông tin khác, giữ nguyên trạng thái: không ghi thêm
		Map<String, Object> renamed = customer("LEAD");
		renamed.put("fullName", "Nguyễn Thị Lan Anh");
		as(sale).body(renamed).when().put(CUSTOMERS + "/" + id).then().statusCode(200);
		as(sale).body(customer("CUSTOMER")).when().put(CUSTOMERS + "/" + id).then().statusCode(200);
		as(sale).body(customer("INACTIVE")).when().put(CUSTOMERS + "/" + id).then().statusCode(200);

		assertThat(history(id)).containsExactly(
				"null>LEAD:" + sale,
				"LEAD>CUSTOMER:" + sale,
				"CUSTOMER>INACTIVE:" + sale);
	}

	@Test
	void shouldNotRecordAnything_whenRequestIsRejected() {
		as(sale).body(customer("LEAD")).when().post(CUSTOMERS).then().statusCode(201);
		// Trùng số điện thoại: không tạo khách nên không có lịch sử thừa
		as(sale).body(customer("CUSTOMER")).when().post(CUSTOMERS).then().statusCode(409);

		assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM customer_status_changes", Long.class))
				.isEqualTo(1);
	}

	private List<String> history(long customerId) {
		return jdbcTemplate.queryForList("""
				SELECT coalesce(from_status, 'null') || '>' || to_status || ':' || changed_by
				FROM customer_status_changes WHERE customer_id = ? ORDER BY id
				""", String.class, customerId);
	}

	private RequestSpecification as(long userId) {
		return given().auth().oauth2(TestTokens.accessToken(jwtEncoder, jwtProperties, userId, "SALE"))
				.contentType(ContentType.JSON);
	}

	private static Map<String, Object> customer(String status) {
		Map<String, Object> body = new HashMap<>();
		body.put("fullName", "Nguyễn Thị Lan");
		body.put("phone", "0911000001");
		body.put("source", "FACEBOOK");
		body.put("status", status);
		return body;
	}

}
