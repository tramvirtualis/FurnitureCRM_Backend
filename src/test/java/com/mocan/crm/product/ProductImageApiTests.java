package com.mocan.crm.product;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;

import java.util.Arrays;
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
class ProductImageApiTests {

	private static final String PRODUCTS = "/api/v1/products";
	private static final String IMAGE_URL = "/api/v1/product-images/[0-9a-f-]{36}\\.";

	private static final byte[] PNG = withHeader(new byte[] { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n' }, 300);
	private static final byte[] JPEG = withHeader(new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0 }, 400);
	private static final byte[] WEBP = withHeader(new byte[] { 'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P' }, 200);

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
	private long designer;

	@BeforeEach
	void setUp() {
		RestAssured.port = port;
		DatabaseCleaner.clean(jdbcTemplate);

		admin = insertUser("admin@mocan.vn", "Quản trị", "ADMIN");
		manager = insertUser("manager@mocan.vn", "Trưởng nhóm", "MANAGER");
		sale = insertUser("sale@mocan.vn", "Sale", "SALE");
		designer = insertUser("designer@mocan.vn", "Thiết kế", "DESIGNER");
	}

	@Test
	void shouldUploadReplaceAndRemoveImage_andServeItPublicly() {
		long id = createProduct();
		as(admin, "ADMIN").when().get(PRODUCTS + "/" + id).then().body("imageUrl", nullValue());

		String pngUrl = upload(manager, "MANAGER", id, "sofa.png", PNG)
				.then().statusCode(200)
				.body("imageUrl", matchesPattern(IMAGE_URL + "png"))
				.extract().path("imageUrl");

		// Thẻ <img> không gửi được token nên ảnh mở công khai, cache lâu vì mỗi lần đổi ảnh là một đường dẫn mới
		byte[] served = given().when().get(pngUrl)
				.then().statusCode(200)
				.contentType("image/png")
				.header("Cache-Control", containsString("immutable"))
				.extract().asByteArray();
		assertThat(served).isEqualTo(PNG);
		as(sale, "SALE").when().get(PRODUCTS).then().body("content[0].imageUrl", equalTo(pngUrl));

		String jpgUrl = upload(admin, "ADMIN", id, "sofa.jpg", JPEG)
				.then().statusCode(200)
				.body("imageUrl", matchesPattern(IMAGE_URL + "jpg"))
				.extract().path("imageUrl");
		given().when().get(jpgUrl).then().statusCode(200).contentType("image/jpeg");
		// Ảnh cũ bị xóa khỏi storage sau khi đổi
		given().when().get(pngUrl).then().statusCode(404).body("code", equalTo("IMAGE_NOT_FOUND"));

		as(manager, "MANAGER").when().delete(PRODUCTS + "/" + id + "/image")
				.then().statusCode(200).body("imageUrl", nullValue());
		given().when().get(jpgUrl).then().statusCode(404);
		as(admin, "ADMIN").when().get(PRODUCTS + "/" + id).then().body("imageUrl", nullValue());
	}

	@Test
	void shouldDetectFormatFromContent_notFromFileName() {
		long id = createProduct();

		// Tên .png nhưng nội dung là WebP: lưu theo nội dung
		upload(admin, "ADMIN", id, "anh.png", WEBP)
				.then().statusCode(200).body("imageUrl", matchesPattern(IMAGE_URL + "webp"));

		upload(admin, "ADMIN", id, "virus.png", "<script>alert(1)</script>".getBytes())
				.then().statusCode(415).body("code", equalTo("IMAGE_FORMAT_UNSUPPORTED"));
		upload(admin, "ADMIN", id, "rong.png", new byte[0])
				.then().statusCode(400).body("code", equalTo("IMAGE_REQUIRED"));
	}

	@Test
	void shouldRejectImageOver5Mb() {
		long id = createProduct();

		upload(admin, "ADMIN", id, "lon.png", withHeader(PNG, 5 * 1024 * 1024 + 1))
				.then().statusCode(413)
				.body("code", equalTo("FILE_TOO_LARGE"))
				.body("detail", containsString("5 MB"));
		as(admin, "ADMIN").when().get(PRODUCTS + "/" + id).then().body("imageUrl", nullValue());
	}

	@Test
	void shouldLetOnlyAdminAndManagerChangeImage() {
		long id = createProduct();

		given().multiPart("file", "sofa.png", PNG, "image/png").when().put(PRODUCTS + "/" + id + "/image")
				.then().statusCode(401);
		upload(sale, "SALE", id, "sofa.png", PNG).then().statusCode(403).body("code", equalTo("FORBIDDEN"));
		upload(designer, "DESIGNER", id, "sofa.png", PNG).then().statusCode(403);
		as(sale, "SALE").when().delete(PRODUCTS + "/" + id + "/image").then().statusCode(403);

		upload(admin, "ADMIN", 999_999, "sofa.png", PNG)
				.then().statusCode(404).body("code", equalTo("PRODUCT_NOT_FOUND"));
	}

	@Test
	void shouldNotServeArbitraryPaths() {
		given().when().get("/api/v1/product-images/khong-co.png")
				.then().statusCode(404).body("code", equalTo("IMAGE_NOT_FOUND"));
		given().when().get("/api/v1/product-images/" + "0".repeat(8) + "-0000-0000-0000-" + "0".repeat(12) + ".png")
				.then().statusCode(404).body("code", equalTo("IMAGE_NOT_FOUND"));
	}

	// ----- Hỗ trợ -----

	private long insertUser(String email, String fullName, String role) {
		return jdbcTemplate.queryForObject(
				"INSERT INTO users (email, password_hash, full_name, role) VALUES (?, 'x', ?, ?) RETURNING id",
				Long.class, email, fullName, role);
	}

	private RequestSpecification as(long userId, String role) {
		return given().auth().oauth2(TestTokens.accessToken(jwtEncoder, jwtProperties, userId, role));
	}

	private Response upload(long userId, String role, long productId, String fileName, byte[] content) {
		return as(userId, role).multiPart("file", fileName, content, "image/png")
				.when().put(PRODUCTS + "/" + productId + "/image");
	}

	private long createProduct() {
		Response response = as(admin, "ADMIN").contentType(ContentType.JSON)
				.body(Map.of("name", "Sofa góc Elba", "category", "SOFA",
						"variants", List.of(Map.of("sku", "SF-ELBA", "name", "Xám", "price", 12_500_000))))
				.when().post(PRODUCTS);
		response.then().statusCode(201);
		return response.jsonPath().getLong("id");
	}

	// Đầu file đúng định dạng, phần sau là byte bất kỳ (backend chỉ nhận dạng theo vài byte đầu)
	private static byte[] withHeader(byte[] header, int size) {
		byte[] content = Arrays.copyOf(header, size);
		for (int i = header.length; i < size; i++) {
			content[i] = (byte) (i % 251);
		}
		return content;
	}

}
