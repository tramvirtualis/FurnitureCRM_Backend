package com.mocan.crm.product;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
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
class ProductApiTests {

	private static final String PRODUCTS = "/api/v1/products";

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
	void shouldCreateProductWithVariants_andNormalizeSku() {
		as(manager, "MANAGER")
				.body(product("Sofa góc Elba", "SOFA",
						variant(" sf-elba-xam ", "Xám, dài 2m4", 12_500_000),
						variant("SF-ELBA-KEM", "Kem, dài 2m4", 13_000_000)))
				.when().post(PRODUCTS)
				.then().statusCode(201)
				.header("Location", endsWith(PRODUCTS + "/1"))
				.body("name", equalTo("Sofa góc Elba"))
				.body("category", equalTo("SOFA"))
				.body("variants.sku", equalTo(List.of("SF-ELBA-XAM", "SF-ELBA-KEM")))
				.body("variants[0].price", equalTo(12_500_000));
	}

	@Test
	void shouldLetEveryRoleReadCatalog_butOnlyAdminAndManagerChangeIt() {
		long id = create(product("Bàn ăn Oslo", "TABLE", variant("BA-OSLO", "Mặt gỗ 1m6", 8_000_000)));
		long variantId = firstVariantId(id);

		as(sale, "SALE").when().get(PRODUCTS).then().statusCode(200).body("totalElements", equalTo(1));
		as(designer, "DESIGNER").when().get(PRODUCTS + "/" + id).then().statusCode(200);
		as(designer, "DESIGNER").when().get(PRODUCTS + "/" + id + "/variants/" + variantId).then().statusCode(200);

		as(sale, "SALE").body(product("Ghế", "CHAIR", variant("GH-01", "Đen", 1_000_000)))
				.when().post(PRODUCTS).then().statusCode(403).body("code", equalTo("FORBIDDEN"));
		as(designer, "DESIGNER").body(Map.of("name", "Đổi tên", "category", "TABLE"))
				.when().put(PRODUCTS + "/" + id).then().statusCode(403);
		as(sale, "SALE").when().delete(PRODUCTS + "/" + id).then().statusCode(403);
		as(sale, "SALE").body(variant("BA-OSLO-2", "Mặt đá", 9_000_000))
				.when().post(PRODUCTS + "/" + id + "/variants").then().statusCode(403);
	}

	@Test
	void shouldRejectDuplicateSku_acrossProductsAndWithinRequest() {
		create(product("Giường Nara", "BED", variant("GI-NARA-16", "1m6", 15_000_000)));

		as(admin, "ADMIN").body(product("Giường khác", "BED", variant("gi-nara-16", "1m6", 9_000_000)))
				.when().post(PRODUCTS)
				.then().statusCode(409)
				.body("code", equalTo("PRODUCT_SKU_EXISTS"))
				// Thông báo nêu đúng SKU bị trùng (đã chuẩn hóa)
				.body("detail", containsString("GI-NARA-16"));

		as(admin, "ADMIN")
				.body(product("Tủ Mori", "WARDROBE",
						variant("TU-MORI", "Trắng", 7_000_000),
						variant("tu-mori", "Trắng", 7_000_000)))
				.when().post(PRODUCTS)
				.then().statusCode(409).body("code", equalTo("PRODUCT_SKU_EXISTS"));

		// Không tạo dở dang sản phẩm nào khi bị từ chối
		assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM products", Long.class)).isEqualTo(1);
	}

	@Test
	void shouldRejectInvalidInput() {
		Map<String, Object> noVariants = product("Kệ sách", "SHELF");
		as(admin, "ADMIN").body(noVariants).when().post(PRODUCTS)
				.then().statusCode(400)
				.body("code", equalTo("VALIDATION_FAILED"))
				.body("errors.field", hasItem("variants"));

		as(admin, "ADMIN").body(product("Kệ sách", "SHELF", variant("KE-01", "Gỗ", -1)))
				.when().post(PRODUCTS)
				.then().statusCode(400).body("errors.field", hasItem("variants[0].price"));

		as(admin, "ADMIN").body(product("Kệ sách", "SHELF", variant("KỆ 01", "Gỗ", 1_000_000)))
				.when().post(PRODUCTS)
				.then().statusCode(400).body("errors.field", hasItem("variants[0].sku"));
	}

	@Test
	void shouldSearchByNameOrSku_filterByCategory_andShowPriceRange() {
		long elba = create(product("Sofa góc Elba", "SOFA",
				variant("SF-ELBA-XAM", "Xám", 12_500_000),
				variant("SF-ELBA-KEM", "Kem", 11_000_000),
				variant("SF-ELBA-DO", "Đỏ", 14_500_000)));
		create(product("Bàn trà Aki", "TABLE", variant("BT-AKI", "Gỗ sồi", 3_200_000)));
		create(product("Armchair Leo", "CHAIR", variant("AC-LEO", "Xanh", 4_000_000)));

		// Biến thể đã xóa không tính vào số biến thể và khoảng giá
		long red = variantIdBySku(elba, "SF-ELBA-DO");
		as(admin, "ADMIN").when().delete(PRODUCTS + "/" + elba + "/variants/" + red).then().statusCode(204);

		as(sale, "SALE").when().get(PRODUCTS)
				.then().statusCode(200)
				.body("content.name", equalTo(List.of("Armchair Leo", "Bàn trà Aki", "Sofa góc Elba")))
				.body("content[2].variantCount", equalTo(2))
				.body("content[2].minPrice", equalTo(11_000_000))
				.body("content[2].maxPrice", equalTo(12_500_000));

		as(sale, "SALE").queryParam("q", "elba").when().get(PRODUCTS)
				.then().body("content.name", equalTo(List.of("Sofa góc Elba")));
		as(sale, "SALE").queryParam("q", "bt-ak").when().get(PRODUCTS)
				.then().body("content.name", equalTo(List.of("Bàn trà Aki")));
		as(sale, "SALE").queryParam("q", "SF-ELBA-DO").when().get(PRODUCTS)
				.then().body("content", hasSize(0));
		as(sale, "SALE").queryParam("category", "CHAIR").when().get(PRODUCTS)
				.then().body("content.name", equalTo(List.of("Armchair Leo")));

		as(sale, "SALE").queryParam("size", 2).queryParam("page", 1).when().get(PRODUCTS)
				.then().statusCode(200)
				.body("content.name", equalTo(List.of("Sofa góc Elba")))
				.body("totalElements", equalTo(3))
				.body("totalPages", equalTo(2));
	}

	@Test
	void shouldUpdateProductAndManageVariants() {
		long id = create(product("Tủ giày Kyo", "CABINET", variant("TG-KYO", "Trắng", 2_500_000)));
		long white = firstVariantId(id);

		as(manager, "MANAGER")
				.body(Map.of("name", "Tủ giày Kyo 3 tầng", "category", "CABINET", "description", "  "))
				.when().put(PRODUCTS + "/" + id)
				.then().statusCode(200)
				.body("name", equalTo("Tủ giày Kyo 3 tầng"))
				.body("description", nullValue())
				.body("variants", hasSize(1));

		Response added = as(manager, "MANAGER").body(variant("tg-kyo-oak", "Vân sồi", 2_900_000))
				.when().post(PRODUCTS + "/" + id + "/variants");
		added.then().statusCode(201).body("sku", equalTo("TG-KYO-OAK"));
		long oak = added.jsonPath().getLong("id");
		added.then().header("Location", endsWith(PRODUCTS + "/" + id + "/variants/" + oak));

		as(manager, "MANAGER").body(variant("TG-KYO-OAK", "Vân sồi", 2_900_000))
				.when().put(PRODUCTS + "/" + id + "/variants/" + white)
				.then().statusCode(409).body("code", equalTo("PRODUCT_SKU_EXISTS"));
		as(manager, "MANAGER").body(variant("TG-KYO-WHITE", "Trắng sữa", 2_600_000))
				.when().put(PRODUCTS + "/" + id + "/variants/" + white)
				.then().statusCode(200)
				.body("sku", equalTo("TG-KYO-WHITE"))
				.body("price", equalTo(2_600_000));

		as(manager, "MANAGER").when().delete(PRODUCTS + "/" + id + "/variants/" + white).then().statusCode(204);
		as(manager, "MANAGER").when().delete(PRODUCTS + "/" + id + "/variants/" + oak)
				.then().statusCode(409).body("code", equalTo("PRODUCT_LAST_VARIANT"));

		as(manager, "MANAGER").when().get(PRODUCTS + "/" + id)
				.then().body("variants.sku", equalTo(List.of("TG-KYO-OAK")));
	}

	@Test
	void shouldNotReachVariantThroughAnotherProduct() {
		long first = create(product("Đèn Luna", "DECOR", variant("DE-LUNA", "Vàng", 1_200_000)));
		long second = create(product("Thảm Sora", "DECOR", variant("TH-SORA", "Xám", 2_000_000)));
		long lunaVariant = firstVariantId(first);

		as(admin, "ADMIN").when().get(PRODUCTS + "/" + second + "/variants/" + lunaVariant)
				.then().statusCode(404).body("code", equalTo("PRODUCT_VARIANT_NOT_FOUND"));
		as(admin, "ADMIN").when().delete(PRODUCTS + "/" + second + "/variants/" + lunaVariant)
				.then().statusCode(404);
	}

	@Test
	void shouldHideDeletedProduct_andFreeItsSkus() {
		long id = create(product("Ghế Eames", "CHAIR", variant("GH-EAMES", "Trắng", 1_500_000)));
		long variantId = firstVariantId(id);

		as(admin, "ADMIN").when().delete(PRODUCTS + "/" + id).then().statusCode(204);

		as(admin, "ADMIN").when().get(PRODUCTS + "/" + id)
				.then().statusCode(404).body("code", equalTo("PRODUCT_NOT_FOUND"));
		as(admin, "ADMIN").when().get(PRODUCTS + "/" + id + "/variants/" + variantId).then().statusCode(404);
		as(admin, "ADMIN").when().get(PRODUCTS).then().body("totalElements", equalTo(0));

		// Dữ liệu vẫn còn trong DB, chỉ được đánh dấu đã xóa
		assertThat(jdbcTemplate.queryForObject(
				"SELECT count(*) FROM product_variants WHERE deleted_at IS NOT NULL", Long.class)).isEqualTo(1);

		create(product("Ghế Eames mới", "CHAIR", variant("GH-EAMES", "Trắng", 1_600_000)));
	}

	private long insertUser(String email, String fullName, String role) {
		Long id = jdbcTemplate.queryForObject(
				"INSERT INTO users (email, password_hash, full_name, role) VALUES (?, 'x', ?, ?) RETURNING id",
				Long.class, email, fullName, role);
		return id;
	}

	private RequestSpecification as(long userId, String role) {
		return given().auth().oauth2(TestTokens.accessToken(jwtEncoder, jwtProperties, userId, role))
				.contentType(ContentType.JSON);
	}

	private long create(Map<String, Object> body) {
		Response response = as(admin, "ADMIN").body(body).when().post(PRODUCTS);
		response.then().statusCode(201);
		return response.jsonPath().getLong("id");
	}

	private long firstVariantId(long productId) {
		return as(admin, "ADMIN").when().get(PRODUCTS + "/" + productId).jsonPath().getLong("variants[0].id");
	}

	private long variantIdBySku(long productId, String sku) {
		return as(admin, "ADMIN").when().get(PRODUCTS + "/" + productId).jsonPath()
				.getLong("variants.find { it.sku == '" + sku + "' }.id");
	}

	@SafeVarargs
	private static Map<String, Object> product(String name, String category, Map<String, Object>... variants) {
		Map<String, Object> body = new HashMap<>();
		body.put("name", name);
		body.put("category", category);
		body.put("variants", List.of(variants));
		return body;
	}

	private static Map<String, Object> variant(String sku, String name, long price) {
		return Map.of("sku", sku, "name", name, "price", price);
	}

}
