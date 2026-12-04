package com.mocan.crm.auth;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import com.mocan.crm.TestcontainersConfiguration;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class AuthApiTests {

	private static final String PASSWORD = "Secret@123";
	private static final String ADMIN_EMAIL = "admin@mocan.vn";
	private static final String SALE_EMAIL = "sale@mocan.vn";

	@LocalServerPort
	private int port;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@BeforeEach
	void setUp() {
		RestAssured.port = port;
		jdbcTemplate.update("DELETE FROM refresh_tokens");
		jdbcTemplate.update("DELETE FROM users");
		userRepository.save(new User(ADMIN_EMAIL, passwordEncoder.encode(PASSWORD), "Quản trị", Role.ADMIN));
		userRepository.save(new User(SALE_EMAIL, passwordEncoder.encode(PASSWORD), "Nhân viên sale", Role.SALE));
	}

	@Test
	void shouldLoginAndReadOwnProfile_whenCredentialsAreValid() {
		Response login = login(SALE_EMAIL, PASSWORD);
		login.then().statusCode(200)
				.body("tokenType", equalTo("Bearer"))
				.body("accessToken", notNullValue())
				.body("refreshToken", notNullValue());

		given().auth().oauth2(login.path("accessToken"))
				.when().get("/api/v1/users/me")
				.then().statusCode(200)
				.body("email", equalTo(SALE_EMAIL))
				.body("role", equalTo("SALE"));
	}

	@Test
	void shouldReturn401WithCode_whenPasswordIsWrong() {
		login(SALE_EMAIL, "wrong-password")
				.then().statusCode(401)
				.body("code", equalTo("INVALID_CREDENTIALS"));
	}

	@Test
	void shouldReturn400WithFieldErrors_whenLoginBodyIsInvalid() {
		given().contentType(ContentType.JSON).body(Map.of("email", "not-an-email", "password", ""))
				.when().post("/api/v1/auth/login")
				.then().statusCode(400)
				.body("code", equalTo("VALIDATION_FAILED"));
	}

	@Test
	void shouldReturn401WithCode_whenAccessTokenIsMissingOrInvalid() {
		given().when().get("/api/v1/users/me")
				.then().statusCode(401).body("code", equalTo("UNAUTHORIZED"));

		given().auth().oauth2("not-a-real-jwt")
				.when().get("/api/v1/users/me")
				.then().statusCode(401).body("code", equalTo("UNAUTHORIZED"));
	}

	@Test
	void shouldReturn403_whenRoleIsNotAllowed() {
		given().auth().oauth2(login(SALE_EMAIL, PASSWORD).path("accessToken"))
				.when().get(AdminOnlyTestController.PATH)
				.then().statusCode(403).body("code", equalTo("FORBIDDEN"));

		given().auth().oauth2(login(ADMIN_EMAIL, PASSWORD).path("accessToken"))
				.when().get(AdminOnlyTestController.PATH)
				.then().statusCode(200);
	}

	@Test
	void shouldIssueNewTokens_andRejectUsedRefreshToken() {
		String firstRefresh = login(SALE_EMAIL, PASSWORD).path("refreshToken");

		Response refreshed = refresh(firstRefresh);
		refreshed.then().statusCode(200);
		String secondRefresh = refreshed.path("refreshToken");
		assertThat(secondRefresh).isNotEqualTo(firstRefresh);

		// Gửi lại token đã dùng: bị từ chối và mọi phiên bị thu hồi, kể cả token mới
		refresh(firstRefresh).then().statusCode(401).body("code", equalTo("INVALID_REFRESH_TOKEN"));
		refresh(secondRefresh).then().statusCode(401).body("code", equalTo("INVALID_REFRESH_TOKEN"));
	}

	@Test
	void shouldRejectRefresh_afterLogout() {
		String refreshToken = login(SALE_EMAIL, PASSWORD).path("refreshToken");

		given().contentType(ContentType.JSON).body(Map.of("refreshToken", refreshToken))
				.when().post("/api/v1/auth/logout")
				.then().statusCode(204);

		refresh(refreshToken).then().statusCode(401).body("code", equalTo("INVALID_REFRESH_TOKEN"));
	}

	private Response login(String email, String password) {
		return given().contentType(ContentType.JSON).body(Map.of("email", email, "password", password))
				.when().post("/api/v1/auth/login");
	}

	private Response refresh(String refreshToken) {
		return given().contentType(ContentType.JSON).body(Map.of("refreshToken", refreshToken))
				.when().post("/api/v1/auth/refresh");
	}

}
