package com.mocan.crm.auth;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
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
import org.springframework.security.crypto.password.PasswordEncoder;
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
class UserManagementApiTests {

	private static final String USERS = "/api/v1/users";
	private static final String PASSWORD = "Secret@123";

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JwtEncoder jwtEncoder;

	@Autowired
	private JwtProperties jwtProperties;

	private long admin;
	private long manager;
	private long saleInTeam;
	private long saleOutside;
	private long team;

	@BeforeEach
	void setUp() {
		RestAssured.port = port;
		DatabaseCleaner.clean(jdbcTemplate);
		admin = insertUser("admin@mocan.vn", "Quản trị", "ADMIN");
		manager = insertUser("manager@mocan.vn", "Trưởng nhóm", "MANAGER");
		saleInTeam = insertUser("sale.a@mocan.vn", "Sale trong nhóm", "SALE");
		saleOutside = insertUser("sale.b@mocan.vn", "Sale ngoài nhóm", "SALE");
		team = jdbcTemplate.queryForObject("INSERT INTO teams (name, manager_id, store_id) VALUES ('Nhóm A', ?, 1) RETURNING id",
				Long.class, manager);
		jdbcTemplate.update("UPDATE users SET team_id = ? WHERE id IN (?, ?)", team, manager, saleInTeam);
	}

	@Test
	void shouldCreateUser_whoCanThenLogIn() {
		as(admin, "ADMIN").body(newUser("Lan.Nguyen@Mocan.vn", "SALE", team))
				.when().post(USERS)
				.then().statusCode(201)
				.header("Location", notNullValue())
				.body("email", equalTo("lan.nguyen@mocan.vn"))
				.body("teamName", equalTo("Nhóm A"))
				.body("active", equalTo(true));

		login("lan.nguyen@mocan.vn", "MatKhau@2026").then().statusCode(200);
	}

	@Test
	void shouldRejectDuplicateEmail_andUnknownTeam() {
		as(admin, "ADMIN").body(newUser("SALE.A@mocan.vn", "SALE", null))
				.when().post(USERS)
				.then().statusCode(409).body("code", equalTo("EMAIL_EXISTS"));

		as(admin, "ADMIN").body(newUser("moi@mocan.vn", "SALE", 999_999L))
				.when().post(USERS)
				.then().statusCode(422).body("code", equalTo("INVALID_TEAM"));
	}

	@Test
	void shouldListAllUsersForAdmin_withFilters() {
		as(admin, "ADMIN").when().get(USERS)
				.then().statusCode(200).body("totalElements", equalTo(4));

		as(admin, "ADMIN").queryParam("role", "SALE").queryParam("q", "ngoài").when().get(USERS)
				.then().body("content.email", equalTo(List.of("sale.b@mocan.vn")));
	}

	@Test
	void shouldShowOnlyTeamMembers_toManager() {
		List<String> emails = as(manager, "MANAGER").when().get(USERS)
				.then().statusCode(200).extract().path("content.email");

		assertThat(emails).containsExactlyInAnyOrder("manager@mocan.vn", "sale.a@mocan.vn");
		as(manager, "MANAGER").when().get(USERS + "/" + saleOutside)
				.then().statusCode(404).body("code", equalTo("USER_NOT_FOUND"));
	}

	@Test
	void shouldForbidSale_fromManagingUsers() {
		as(saleInTeam, "SALE").when().get(USERS).then().statusCode(403);
		as(manager, "MANAGER").body(newUser("x@mocan.vn", "SALE", null)).when().post(USERS)
				.then().statusCode(403);
	}

	@Test
	void shouldUpdateRoleAndTeam() {
		Map<String, Object> body = new HashMap<>();
		body.put("email", "sale.b@mocan.vn");
		body.put("fullName", "Sale B (đã lên trưởng nhóm)");
		body.put("role", "MANAGER");
		body.put("teamId", team);

		as(admin, "ADMIN").body(body).when().put(USERS + "/" + saleOutside)
				.then().statusCode(200)
				.body("role", equalTo("MANAGER"))
				.body("teamId", equalTo((int) team));
	}

	@Test
	void shouldBlockLogin_andRevokeSessions_whenDeactivated() {
		String refreshToken = login("sale.a@mocan.vn", PASSWORD).path("refreshToken");

		as(admin, "ADMIN").when().post(USERS + "/" + saleInTeam + "/deactivate")
				.then().statusCode(200).body("active", equalTo(false));

		login("sale.a@mocan.vn", PASSWORD).then().statusCode(403).body("code", equalTo("ACCOUNT_DISABLED"));
		refresh(refreshToken).then().statusCode(401).body("code", equalTo("INVALID_REFRESH_TOKEN"));

		as(admin, "ADMIN").when().post(USERS + "/" + saleInTeam + "/activate")
				.then().statusCode(200).body("active", equalTo(true));
		login("sale.a@mocan.vn", PASSWORD).then().statusCode(200);
	}

	@Test
	void shouldNotDeactivateSelf_orLastAdmin() {
		as(admin, "ADMIN").when().post(USERS + "/" + admin + "/deactivate")
				.then().statusCode(409).body("code", equalTo("CANNOT_DEACTIVATE_SELF"));

		// Hạ quyền ADMIN duy nhất bị chặn; khi đã có ADMIN khác thì được
		Map<String, Object> demote = new HashMap<>();
		demote.put("email", "admin@mocan.vn");
		demote.put("fullName", "Quản trị");
		demote.put("role", "SALE");
		as(admin, "ADMIN").body(demote).when().put(USERS + "/" + admin)
				.then().statusCode(409).body("code", equalTo("LAST_ADMIN"));

		long secondAdmin = insertUser("admin2@mocan.vn", "Quản trị 2", "ADMIN");
		as(secondAdmin, "ADMIN").body(demote).when().put(USERS + "/" + admin)
				.then().statusCode(200).body("role", equalTo("SALE"));
	}

	@Test
	void shouldResetPassword_andRevokeOldSessions() {
		String refreshToken = login("sale.a@mocan.vn", PASSWORD).path("refreshToken");

		as(admin, "ADMIN").body(Map.of("newPassword", "MoiHoanToan@1"))
				.when().post(USERS + "/" + saleInTeam + "/reset-password")
				.then().statusCode(204);

		login("sale.a@mocan.vn", PASSWORD).then().statusCode(401);
		login("sale.a@mocan.vn", "MoiHoanToan@1").then().statusCode(200);
		refresh(refreshToken).then().statusCode(401);
	}

	@Test
	void shouldChangeOwnPassword_andKeepCurrentSessionWithNewTokens() {
		Response session = login("sale.a@mocan.vn", PASSWORD);
		String accessToken = session.path("accessToken");

		given().auth().oauth2(accessToken).contentType(ContentType.JSON)
				.body(Map.of("currentPassword", "sai-mat-khau", "newPassword", "MatKhauMoi@1"))
				.when().post(USERS + "/me/password")
				.then().statusCode(400).body("code", equalTo("INVALID_CURRENT_PASSWORD"));

		String newRefresh = given().auth().oauth2(accessToken).contentType(ContentType.JSON)
				.body(Map.of("currentPassword", PASSWORD, "newPassword", "MatKhauMoi@1"))
				.when().post(USERS + "/me/password")
				.then().statusCode(200).extract().path("refreshToken");

		// Phiên hiện tại dùng tiếp bằng token mới; token cũ không còn hiệu lực
		refresh(newRefresh).then().statusCode(200);
		refresh(session.path("refreshToken")).then().statusCode(401);
		login("sale.a@mocan.vn", "MatKhauMoi@1").then().statusCode(200);
	}

	@Test
	void shouldIncludeTeamName_inOwnProfile() {
		as(saleInTeam, "SALE").when().get(USERS + "/me")
				.then().statusCode(200).body("teamName", equalTo("Nhóm A"));
	}

	private long insertUser(String email, String fullName, String role) {
		return jdbcTemplate.queryForObject(
				"INSERT INTO users (email, password_hash, full_name, role) VALUES (?, ?, ?, ?) RETURNING id",
				Long.class, email, passwordEncoder.encode(PASSWORD), fullName, role);
	}

	private RequestSpecification as(long userId, String role) {
		return given().auth().oauth2(TestTokens.accessToken(jwtEncoder, jwtProperties, userId, role))
				.contentType(ContentType.JSON);
	}

	private static Map<String, Object> newUser(String email, String role, Long teamId) {
		Map<String, Object> body = new HashMap<>();
		body.put("email", email);
		body.put("fullName", "Nhân viên mới");
		body.put("role", role);
		body.put("teamId", teamId);
		body.put("password", "MatKhau@2026");
		return body;
	}

	private static Response login(String email, String password) {
		return given().contentType(ContentType.JSON).body(Map.of("email", email, "password", password))
				.when().post("/api/v1/auth/login");
	}

	private static Response refresh(String refreshToken) {
		return given().contentType(ContentType.JSON).body(Map.of("refreshToken", refreshToken))
				.when().post("/api/v1/auth/refresh");
	}

}
