package com.mocan.crm.product;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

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
import io.restassured.path.json.JsonPath;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class ProductAttributeApiTests {

	private static final String ATTRIBUTES = "/api/v1/product-attributes";
	private static final String CATEGORIES = "/api/v1/product-categories";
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
	private long sale;

	// Màu: Xám, Kem; Kích thước: 2m4, 2m8; bộ của SOFA là Màu (bắt buộc), Kích thước (bắt buộc)
	private long color;
	private long size;
	private long grey;
	private long cream;
	private long small;
	private long large;

	@BeforeEach
	void setUp() {
		RestAssured.port = port;
		DatabaseCleaner.clean(jdbcTemplate);
		admin = insertUser("admin@mocan.vn", "ADMIN");
		sale = insertUser("sale@mocan.vn", "SALE");

		JsonPath colorBody = createAttribute("Màu", "Xám", "Kem");
		color = colorBody.getLong("id");
		grey = colorBody.getLong("values[0].id");
		cream = colorBody.getLong("values[1].id");
		JsonPath sizeBody = createAttribute("Kích thước", "2m4", "2m8");
		size = sizeBody.getLong("id");
		small = sizeBody.getLong("values[0].id");
		large = sizeBody.getLong("values[1].id");
		setCategory("SOFA", item(color, true), item(size, true)).then().statusCode(200);
	}

	@Test
	void shouldBuildVariantNameFromValues_inCategoryOrder() {
		as(sale, "SALE").when().get(CATEGORIES + "/SOFA")
				.then().statusCode(200)
				.body("attributes.name", equalTo(List.of("Màu", "Kích thước")))
				.body("attributes[1].values.value", equalTo(List.of("2m4", "2m8")));

		Response created = as(admin, "ADMIN")
				.body(product("Sofa góc Elba", "SOFA", variant("SF-ELBA-XAM-24", 12_500_000, small, grey)))
				.when().post(PRODUCTS);
		created.then().statusCode(201)
				.body("variants[0].name", equalTo("Xám, 2m4"))
				.body("variants[0].options.attributeName", equalTo(List.of("Màu", "Kích thước")))
				.body("variants[0].options.value", equalTo(List.of("Xám", "2m4")));

		as(sale, "SALE").when().get(ATTRIBUTES)
				.then().statusCode(200)
				.body("name", equalTo(List.of("Kích thước", "Màu")))
				.body("[1].categories", equalTo(List.of("SOFA")));
	}

	@Test
	void shouldRejectInvalidOrDuplicateOptions() {
		long material = createAttribute("Chất liệu", "Vải").getLong("values[0].id");

		as(admin, "ADMIN").body(product("Sofa", "SOFA", variant("SF-1", 1, grey)))
				.when().post(PRODUCTS)
				.then().statusCode(422)
				.body("code", equalTo("PRODUCT_VARIANT_OPTIONS_INVALID"));
		as(admin, "ADMIN").body(product("Sofa", "SOFA", variant("SF-1", 1, grey, small, material)))
				.when().post(PRODUCTS)
				.then().statusCode(422).body("code", equalTo("PRODUCT_VARIANT_OPTIONS_INVALID"));
		as(admin, "ADMIN").body(product("Sofa", "SOFA", variant("SF-1", 1, grey, cream, small)))
				.when().post(PRODUCTS)
				.then().statusCode(422).body("code", equalTo("PRODUCT_VARIANT_OPTIONS_INVALID"));
		as(admin, "ADMIN")
				.body(product("Sofa", "SOFA", variant("SF-1", 1, grey, small), variant("SF-2", 1, small, grey)))
				.when().post(PRODUCTS)
				.then().statusCode(409).body("code", equalTo("PRODUCT_VARIANT_OPTIONS_EXIST"));

		long id = createProduct(product("Sofa", "SOFA", variant("SF-1", 1, grey, small)));
		as(admin, "ADMIN").body(variant("SF-2", 1, grey, small))
				.when().post(PRODUCTS + "/" + id + "/variants")
				.then().statusCode(409)
				.body("code", equalTo("PRODUCT_VARIANT_OPTIONS_EXIST"))
				.body("detail", containsString("2m4"));
		// Sản phẩm khác dùng cùng bộ giá trị thì được
		createProduct(product("Sofa khác", "SOFA", variant("SF-3", 1, grey, small)));
	}

	@Test
	void shouldUseFreeTextName_whenCategoryHasNoAttributes() {
		Map<String, Object> noName = variant("KH-1", 500_000);
		as(admin, "ADMIN").body(product("Gối tựa", "OTHER", noName))
				.when().post(PRODUCTS)
				.then().statusCode(422).body("code", equalTo("PRODUCT_VARIANT_NAME_REQUIRED"));

		Map<String, Object> named = new HashMap<>(noName);
		named.put("name", "  Vuông 45cm ");
		as(admin, "ADMIN").body(product("Gối tựa", "OTHER", named))
				.when().post(PRODUCTS)
				.then().statusCode(201)
				.body("variants[0].name", equalTo("Vuông 45cm"))
				.body("variants[0].options", hasSize(0));
	}

	@Test
	void shouldRenameVariants_whenValueRenamedOrSetReordered() {
		long id = createProduct(product("Sofa", "SOFA",
				variant("SF-1", 1, grey, small), variant("SF-2", 1, cream, large)));

		as(admin, "ADMIN").body(Map.of("value", "Xám tro"))
				.when().put(ATTRIBUTES + "/" + color + "/values/" + grey)
				.then().statusCode(200).body("value", equalTo("Xám tro"));
		as(admin, "ADMIN").when().get(PRODUCTS + "/" + id)
				.then().body("variants.name", equalTo(List.of("Xám tro, 2m4", "Kem, 2m8")));

		setCategory("SOFA", item(size, true), item(color, true)).then().statusCode(200);
		as(admin, "ADMIN").when().get(PRODUCTS + "/" + id)
				.then().body("variants.name", equalTo(List.of("2m4, Xám tro", "2m8, Kem")))
				.body("variants[0].options.attributeName", equalTo(List.of("Kích thước", "Màu")));
	}

	@Test
	void shouldOnlyDeactivateUsedValues() {
		long id = createProduct(product("Sofa", "SOFA", variant("SF-1", 1, grey, small)));
		long variantId = as(admin, "ADMIN").when().get(PRODUCTS + "/" + id).jsonPath().getLong("variants[0].id");

		as(admin, "ADMIN").when().delete(ATTRIBUTES + "/" + color + "/values/" + grey)
				.then().statusCode(409).body("code", equalTo("PRODUCT_ATTRIBUTE_VALUE_IN_USE"));
		as(admin, "ADMIN").body(Map.of("value", "Xám", "active", false))
				.when().put(ATTRIBUTES + "/" + color + "/values/" + grey)
				.then().statusCode(200).body("active", equalTo(false));

		// Biến thể mới không chọn được, biến thể đang có vẫn giữ được khi sửa
		as(admin, "ADMIN").body(variant("SF-2", 1, grey, large))
				.when().post(PRODUCTS + "/" + id + "/variants")
				.then().statusCode(422).body("code", equalTo("PRODUCT_VARIANT_OPTIONS_INVALID"));
		as(admin, "ADMIN").body(variant("SF-1", 2, grey, small))
				.when().put(PRODUCTS + "/" + id + "/variants/" + variantId)
				.then().statusCode(200).body("price", equalTo(2));
		// Đổi sang giá trị khác của cùng thuộc tính
		as(admin, "ADMIN").body(variant("SF-1", 2, cream, small))
				.when().put(PRODUCTS + "/" + id + "/variants/" + variantId)
				.then().statusCode(200).body("name", equalTo("Kem, 2m4"));

		as(admin, "ADMIN").when().delete(ATTRIBUTES + "/" + size + "/values/" + large).then().statusCode(204);
		as(admin, "ADMIN").when().delete(ATTRIBUTES + "/" + size)
				.then().statusCode(409).body("code", equalTo("PRODUCT_ATTRIBUTE_IN_USE"));
	}

	@Test
	void shouldKeepVariantsFittingTheirCategorySet() {
		long material = createAttribute("Chất liệu bọc", "Vải bố").getLong("id");
		long id = createProduct(product("Sofa", "SOFA", variant("SF-1", 1, grey, small)));

		// Thêm thuộc tính bắt buộc mà biến thể chưa có, hoặc bỏ thuộc tính biến thể đang dùng: đều bị chặn
		setCategory("SOFA", item(color, true), item(size, true), item(material, true))
				.then().statusCode(409)
				.body("code", equalTo("PRODUCT_CATEGORY_ATTRIBUTES_MISMATCH"))
				.body("detail", containsString("SF-1"));
		setCategory("SOFA", item(color, true)).then().statusCode(409);
		setCategory("SOFA", item(color, true), item(size, true), item(material, false)).then().statusCode(200)
				.body("attributes.required", equalTo(List.of(true, true, false)));
		setCategory("SOFA", item(color, true), item(color, false))
				.then().statusCode(422).body("code", equalTo("PRODUCT_CATEGORY_ATTRIBUTES_INVALID"));

		// Loại OTHER không có bộ thuộc tính nên sofa có giá trị thuộc tính không đổi sang được
		Map<String, Object> toOther = Map.of("name", "Sofa", "category", "OTHER");
		as(admin, "ADMIN").body(toOther).when().put(PRODUCTS + "/" + id)
				.then().statusCode(409).body("code", equalTo("PRODUCT_CATEGORY_ATTRIBUTES_MISMATCH"));
		setCategory("CHAIR", item(size, true), item(color, false)).then().statusCode(200);
		as(admin, "ADMIN").body(Map.of("name", "Ghế", "category", "CHAIR")).when().put(PRODUCTS + "/" + id)
				.then().statusCode(200).body("variants[0].name", equalTo("2m4, Xám"));

		as(admin, "ADMIN").when().delete(ATTRIBUTES + "/" + material)
				.then().statusCode(409).body("detail", containsString("SOFA"));
	}

	@Test
	void shouldValidateAttributeNames_andLimitEditingToAdminAndManager() {
		as(admin, "ADMIN").body(Map.of("name", " màu "))
				.when().post(ATTRIBUTES)
				.then().statusCode(409).body("code", equalTo("PRODUCT_ATTRIBUTE_EXISTS"));
		as(admin, "ADMIN").body(Map.of("name", "Chân", "values", List.of("Gỗ", "gỗ")))
				.when().post(ATTRIBUTES)
				.then().statusCode(409).body("code", equalTo("PRODUCT_ATTRIBUTE_VALUE_EXISTS"));
		as(admin, "ADMIN").body(Map.of("value", "XÁM"))
				.when().post(ATTRIBUTES + "/" + color + "/values")
				.then().statusCode(409).body("code", equalTo("PRODUCT_ATTRIBUTE_VALUE_EXISTS"));
		as(admin, "ADMIN").body(Map.of("value", "Đen"))
				.when().post(ATTRIBUTES + "/" + color + "/values")
				.then().statusCode(201).body("active", equalTo(true));
		as(admin, "ADMIN").when().get(ATTRIBUTES + "/" + color)
				.then().body("values.value", equalTo(List.of("Xám", "Kem", "Đen")));
		as(admin, "ADMIN").body(Map.of("value", "Xám")).when().put(ATTRIBUTES + "/" + size + "/values/" + grey)
				.then().statusCode(404).body("code", equalTo("PRODUCT_ATTRIBUTE_VALUE_NOT_FOUND"));

		as(sale, "SALE").body(Map.of("name", "Chân")).when().post(ATTRIBUTES).then().statusCode(403);
		as(sale, "SALE").body(Map.of("value", "Đỏ")).when().post(ATTRIBUTES + "/" + color + "/values")
				.then().statusCode(403);
		as(sale, "SALE").body(Map.of("attributes", List.of())).when().put(CATEGORIES + "/SOFA/attributes")
				.then().statusCode(403);
		as(sale, "SALE").when().get(CATEGORIES).then().statusCode(200).body("$", hasSize(9));
	}

	@Test
	void shouldSaveProductSpecs() {
		Map<String, Object> body = product("Sofa", "SOFA", variant("SF-1", 1, grey, small));
		body.putAll(Map.of("widthCm", 240, "depthCm", 160, "heightCm", 85,
				"material", "Khung gỗ dầu", "warrantyMonths", 24));
		long id = createProduct(body);

		as(admin, "ADMIN").when().get(PRODUCTS + "/" + id)
				.then().body("widthCm", equalTo(240))
				.body("material", equalTo("Khung gỗ dầu"))
				.body("warrantyMonths", equalTo(24));

		as(admin, "ADMIN").body(Map.of("name", "Sofa", "category", "SOFA", "widthCm", 0))
				.when().put(PRODUCTS + "/" + id)
				.then().statusCode(400).body("errors[0].field", equalTo("widthCm"));
	}

	private JsonPath createAttribute(String name, String... values) {
		Response response = as(admin, "ADMIN").body(Map.of("name", name, "values", List.of(values)))
				.when().post(ATTRIBUTES);
		response.then().statusCode(201);
		return response.jsonPath();
	}

	private Response setCategory(String category, Map<?, ?>... items) {
		return as(admin, "ADMIN").body(Map.of("attributes", List.of(items)))
				.when().put(CATEGORIES + "/" + category + "/attributes");
	}

	private static Map<String, Object> item(long attributeId, boolean required) {
		return Map.of("attributeId", attributeId, "required", required);
	}

	private long createProduct(Map<String, Object> body) {
		Response response = as(admin, "ADMIN").body(body).when().post(PRODUCTS);
		response.then().statusCode(201);
		return response.jsonPath().getLong("id");
	}

	private long insertUser(String email, String role) {
		return jdbcTemplate.queryForObject(
				"INSERT INTO users (email, password_hash, full_name, role) VALUES (?, 'x', ?, ?) RETURNING id",
				Long.class, email, role, role);
	}

	private RequestSpecification as(long userId, String role) {
		return given().auth().oauth2(TestTokens.accessToken(jwtEncoder, jwtProperties, userId, role))
				.contentType(ContentType.JSON);
	}

	@SafeVarargs
	private static Map<String, Object> product(String name, String category, Map<String, Object>... variants) {
		Map<String, Object> body = new HashMap<>();
		body.put("name", name);
		body.put("category", category);
		body.put("variants", List.of(variants));
		return body;
	}

	private static Map<String, Object> variant(String sku, long price, Long... valueIds) {
		return Map.of("sku", sku, "price", price, "attributeValueIds", List.of(valueIds));
	}

}
