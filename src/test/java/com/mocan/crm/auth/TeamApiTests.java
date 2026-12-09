package com.mocan.crm.auth;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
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
class TeamApiTests {

	private static final String TEAMS = "/api/v1/teams";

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
	private long managerB;
	private long sale;

	@BeforeEach
	void setUp() {
		RestAssured.port = port;
		DatabaseCleaner.clean(jdbcTemplate);
		admin = insertUser("admin@mocan.vn", "Quản trị", "ADMIN");
		managerA = insertUser("manager.a@mocan.vn", "Trưởng nhóm A", "MANAGER");
		managerB = insertUser("manager.b@mocan.vn", "Trưởng nhóm B", "MANAGER");
		sale = insertUser("sale@mocan.vn", "Sale", "SALE");
	}

	@Test
	void shouldCreateTeam_withManagerName() {
		as(admin, "ADMIN").body(team("Nhóm Quận 1", managerA))
				.when().post(TEAMS)
				.then().statusCode(201)
				.body("name", equalTo("Nhóm Quận 1"))
				.body("managerName", equalTo("Trưởng nhóm A"))
				.body("memberCount", equalTo(0));
	}

	@Test
	void shouldRejectDuplicateName_andNonManagerLeader() {
		create(team("Nhóm Quận 1", managerA));

		as(admin, "ADMIN").body(team("nhóm quận 1", null)).when().post(TEAMS)
				.then().statusCode(409).body("code", equalTo("TEAM_NAME_EXISTS"));
		as(admin, "ADMIN").body(team("Nhóm Quận 3", sale)).when().post(TEAMS)
				.then().statusCode(422).body("code", equalTo("INVALID_MANAGER"));
	}

	@Test
	void shouldListTeamsWithMemberCount_andLimitManagerToOwnTeams() {
		long teamA = create(team("Nhóm A", managerA));
		create(team("Nhóm B", managerB));
		jdbcTemplate.update("UPDATE users SET team_id = ? WHERE id IN (?, ?)", teamA, managerA, sale);

		as(admin, "ADMIN").when().get(TEAMS)
				.then().statusCode(200)
				.body("content.name", equalTo(List.of("Nhóm A", "Nhóm B")))
				.body("content.memberCount", equalTo(List.of(2, 0)));

		as(managerA, "MANAGER").when().get(TEAMS)
				.then().statusCode(200).body("content.name", equalTo(List.of("Nhóm A")));
		as(sale, "SALE").when().get(TEAMS).then().statusCode(403);
	}

	@Test
	void shouldUpdateTeam_andRemoveManager() {
		long id = create(team("Nhóm A", managerA));

		as(admin, "ADMIN").body(team("Nhóm A mới", null)).when().put(TEAMS + "/" + id)
				.then().statusCode(200)
				.body("name", equalTo("Nhóm A mới"))
				.body("managerId", nullValue());
	}

	@Test
	void shouldDeleteOnlyEmptyTeam() {
		long id = create(team("Nhóm A", managerA));
		jdbcTemplate.update("UPDATE users SET team_id = ? WHERE id = ?", id, sale);

		as(admin, "ADMIN").when().delete(TEAMS + "/" + id)
				.then().statusCode(409).body("code", equalTo("TEAM_NOT_EMPTY"));

		jdbcTemplate.update("UPDATE users SET team_id = NULL WHERE id = ?", sale);
		as(admin, "ADMIN").when().delete(TEAMS + "/" + id).then().statusCode(204);
	}

	private long insertUser(String email, String fullName, String role) {
		return jdbcTemplate.queryForObject(
				"INSERT INTO users (email, password_hash, full_name, role) VALUES (?, 'x', ?, ?) RETURNING id",
				Long.class, email, fullName, role);
	}

	private RequestSpecification as(long userId, String role) {
		return given().auth().oauth2(TestTokens.accessToken(jwtEncoder, jwtProperties, userId, role))
				.contentType(ContentType.JSON);
	}

	private long create(Map<String, Object> body) {
		Response response = as(admin, "ADMIN").body(body).when().post(TEAMS);
		response.then().statusCode(201);
		return response.jsonPath().getLong("id");
	}

	private static Map<String, Object> team(String name, Long managerId) {
		Map<String, Object> body = new HashMap<>();
		body.put("name", name);
		body.put("managerId", managerId);
		body.put("storeId", DatabaseCleaner.MAIN_STORE_ID);
		return body;
	}

}
