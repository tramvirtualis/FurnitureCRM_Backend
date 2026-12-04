package com.mocan.crm;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import io.restassured.RestAssured;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class HealthEndpointTests {

	@LocalServerPort
	private int port;

	@BeforeEach
	void setUp() {
		RestAssured.port = port;
	}

	@Test
	void shouldReturnUp_whenHealthCalledWithoutLogin() {
		given()
				.when().get("/actuator/health")
				.then().statusCode(200).body("status", equalTo("UP"));
	}

	@Test
	void shouldReturn401_whenProtectedEndpointCalledWithoutLogin() {
		given()
				.when().get("/api/v1/customers")
				.then().statusCode(401);
	}

}
