package com.mocan.crm.project;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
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
import io.restassured.specification.RequestSpecification;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class ProjectApiTests {

	private static final String PROJECTS = "/api/v1/projects";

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
	private long saleA;
	private long saleB;
	private long designer;
	private long otherDesigner;
	private long customerA;
	private long customerB;

	@BeforeEach
	void setUp() {
		RestAssured.port = port;
		DatabaseCleaner.clean(jdbcTemplate);

		admin = insertUser("admin@mocan.vn", "Quản trị", "ADMIN");
		managerA = insertUser("manager.a@mocan.vn", "Trưởng nhóm A", "MANAGER");
		saleA = insertUser("sale.a@mocan.vn", "Sale A", "SALE");
		saleB = insertUser("sale.b@mocan.vn", "Sale B", "SALE");
		designer = insertUser("designer@mocan.vn", "Nhà thiết kế", "DESIGNER");
		otherDesigner = insertUser("designer2@mocan.vn", "Thiết kế khác", "DESIGNER");
		long teamA = jdbcTemplate.queryForObject(
				"INSERT INTO teams (name, manager_id, store_id) VALUES ('Nhóm A', ?, 1) RETURNING id", Long.class, managerA);
		jdbcTemplate.update("UPDATE users SET team_id = ? WHERE id IN (?, ?)", teamA, managerA, saleA);
		customerA = insertCustomer("Nguyễn Thị Lan", "0911000001", saleA);
		customerB = insertCustomer("Trần Văn Bình", "0911000002", saleB);
	}

	@Test
	void shouldCreateProjectAtSurvey_ownedByCustomersSale_withFirstHistoryEntry() {
		Map<String, Object> body = project("Căn hộ Vinhomes 3PN", customerA);
		body.put("designerId", designer);
		body.put("budget", 450_000_000);
		body.put("expectedHandoverDate", "2027-03-15");

		as(managerA, "MANAGER").body(body).when().post(PROJECTS)
				.then().statusCode(201)
				.body("code", equalTo("DA000001"))
				.body("stage", equalTo("SURVEY"))
				.body("ownerId", equalTo((int) saleA))
				.body("ownerName", equalTo("Sale A"))
				.body("customerName", equalTo("Nguyễn Thị Lan"))
				.body("designerName", equalTo("Nhà thiết kế"))
				.body("budget", equalTo(450_000_000))
				.body("expectedHandoverDate", equalTo("2027-03-15"))
				.body("history", hasSize(1))
				.body("history[0].fromStage", nullValue())
				.body("history[0].toStage", equalTo("SURVEY"))
				.body("history[0].changedByName", equalTo("Trưởng nhóm A"));
	}

	@Test
	void shouldRejectCustomerOutOfScope_andDesignerWhoIsNotADesigner() {
		as(saleA, "SALE").body(project("Nhà phố", customerB)).when().post(PROJECTS)
				.then().statusCode(422).body("code", equalTo("INVALID_CUSTOMER"));

		Map<String, Object> body = project("Nhà phố", customerA);
		body.put("designerId", saleB);
		as(saleA, "SALE").body(body).when().post(PROJECTS)
				.then().statusCode(422).body("code", equalTo("INVALID_DESIGNER"));

		Map<String, Object> blank = project(" ", customerA);
		blank.put("budget", -1);
		as(saleA, "SALE").body(blank).when().post(PROJECTS)
				.then().statusCode(400).body("code", equalTo("VALIDATION_FAILED"));
	}

	@Test
	void shouldMoveOneStageAtATime_andRequireNoteWhenGoingBack() {
		long id = create(saleA, "SALE", project("Biệt thự Thảo Điền", customerA));

		move(saleA, "SALE", id, "DESIGN", null).then().statusCode(200).body("stage", equalTo("DESIGN"));
		// Nhảy cóc qua báo giá không được
		move(saleA, "SALE", id, "CONTRACT", null)
				.then().statusCode(409).body("code", equalTo("INVALID_STAGE_CHANGE"));
		// Lùi lại phải ghi lý do
		move(saleA, "SALE", id, "SURVEY", " ")
				.then().statusCode(422).body("code", equalTo("STAGE_NOTE_REQUIRED"));
		move(saleA, "SALE", id, "SURVEY", "Khách đổi mặt bằng, khảo sát lại")
				.then().statusCode(200)
				.body("stage", equalTo("SURVEY"))
				.body("history.toStage", contains("SURVEY", "DESIGN", "SURVEY"))
				.body("history[2].fromStage", equalTo("DESIGN"))
				.body("history[2].note", equalTo("Khách đổi mặt bằng, khảo sát lại"));
	}

	@Test
	void shouldCloseAtHandoverOrCancel() {
		long id = create(saleA, "SALE", project("Văn phòng Quận 1", customerA));
		for (String stage : new String[] { "DESIGN", "QUOTATION", "CONTRACT", "PRODUCTION", "INSTALLATION",
				"HANDOVER" }) {
			move(saleA, "SALE", id, stage, null).then().statusCode(200);
		}
		// Bàn giao xong là đóng: không lùi, không hủy, không sửa
		move(saleA, "SALE", id, "INSTALLATION", "Lắp thiếu")
				.then().statusCode(409).body("code", equalTo("PROJECT_CLOSED"));
		as(saleA, "SALE").body(Map.of("reason", "x")).when().post(PROJECTS + "/" + id + "/cancel")
				.then().statusCode(409).body("code", equalTo("PROJECT_CLOSED"));

		long other = create(saleA, "SALE", project("Nhà phố Gò Vấp", customerA));
		as(saleA, "SALE").body(Map.of("reason", " ")).when().post(PROJECTS + "/" + other + "/cancel")
				.then().statusCode(400);
		as(saleA, "SALE").body(Map.of("reason", "Khách chọn đơn vị khác")).when()
				.post(PROJECTS + "/" + other + "/cancel")
				.then().statusCode(200)
				.body("stage", equalTo("CANCELLED"))
				.body("cancelReason", equalTo("Khách chọn đơn vị khác"))
				.body("history[1].toStage", equalTo("CANCELLED"));
		as(saleA, "SALE").body(project("Đổi tên", customerA)).when().put(PROJECTS + "/" + other)
				.then().statusCode(409).body("code", equalTo("PROJECT_CLOSED"));
	}

	@Test
	void shouldLetAssignedDesignerViewAndMoveStage_butNotCreateOrCancel() {
		Map<String, Object> body = project("Căn hộ Masteri", customerA);
		body.put("designerId", designer);
		long id = create(saleA, "SALE", body);

		as(designer, "DESIGNER").when().get(PROJECTS + "/" + id).then().statusCode(200);
		as(designer, "DESIGNER").when().get(PROJECTS).then().body("totalElements", equalTo(1));
		move(designer, "DESIGNER", id, "DESIGN", null).then().statusCode(200);

		as(otherDesigner, "DESIGNER").when().get(PROJECTS + "/" + id).then().statusCode(404);
		as(otherDesigner, "DESIGNER").when().get(PROJECTS).then().body("totalElements", equalTo(0));
		as(designer, "DESIGNER").body(project("Mới", customerA)).when().post(PROJECTS).then().statusCode(403);
		as(designer, "DESIGNER").body(Map.of("reason", "x")).when().post(PROJECTS + "/" + id + "/cancel")
				.then().statusCode(403);
	}

	@Test
	void shouldTakeStoreFromOwnersTeam_andKeepItWhenEditing() {
		long hanoi = jdbcTemplate.queryForObject(
				"INSERT INTO stores (code, name) VALUES ('HN', 'Chi nhánh Hà Nội') RETURNING id", Long.class);
		long id = create(managerA, "MANAGER", project("Căn hộ Times City", customerA));
		as(saleA, "SALE").when().get(PROJECTS + "/" + id).then()
				.body("storeId", equalTo((int) DatabaseCleaner.MAIN_STORE_ID))
				.body("storeName", equalTo("Chi nhánh chính"));

		Map<String, Object> body = project("Căn hộ Times City", customerA);
		body.put("storeId", hanoi);
		as(saleA, "SALE").body(body).when().put(PROJECTS + "/" + id)
				.then().statusCode(200).body("storeName", equalTo("Chi nhánh Hà Nội"));
		as(saleA, "SALE").body(project("Căn hộ Times City 2PN", customerA)).when().put(PROJECTS + "/" + id)
				.then().statusCode(200).body("storeId", equalTo((int) hanoi));
		as(saleA, "SALE").when().get(PROJECTS + "?storeId=" + hanoi)
				.then().body("content.id", contains((int) id))
				.body("content[0].storeName", equalTo("Chi nhánh Hà Nội"));
	}

	@Test
	void shouldScopeProjectsLikeOrders() {
		long mine = create(saleA, "SALE", project("Dự án sale A", customerA));
		// Sale B chưa thuộc nhóm nào nên không suy ra được chi nhánh, phải chọn
		Map<String, Object> ofB = project("Dự án sale B", customerB);
		as(saleB, "SALE").body(ofB).when().post(PROJECTS)
				.then().statusCode(422).body("code", equalTo("STORE_REQUIRED"));
		ofB.put("storeId", DatabaseCleaner.MAIN_STORE_ID);
		long theirs = create(saleB, "SALE", ofB);

		as(saleA, "SALE").when().get(PROJECTS).then().body("totalElements", equalTo(1));
		as(saleA, "SALE").when().get(PROJECTS + "/" + theirs).then().statusCode(404)
				.body("code", equalTo("PROJECT_NOT_FOUND"));
		as(managerA, "MANAGER").when().get(PROJECTS).then().body("content.id", contains((int) mine));
		as(admin, "ADMIN").when().get(PROJECTS + "?q=sale B").then().body("content.id", contains((int) theirs));
		as(admin, "ADMIN").when().get(PROJECTS + "?q=DA000001").then().body("content.id", contains((int) mine));
		given().when().get(PROJECTS).then().statusCode(401);
	}

	@Test
	void shouldGroupActiveProjectsByStage_longestWaitingFirst() {
		long first = create(saleA, "SALE", project("Dự án 1", customerA));
		long second = create(saleA, "SALE", project("Dự án 2", customerA));
		long third = create(saleA, "SALE", project("Dự án 3", customerA));
		move(saleA, "SALE", third, "DESIGN", null);
		long cancelled = create(saleA, "SALE", project("Dự án hủy", customerA));
		as(saleA, "SALE").body(Map.of("reason", "Khách hủy")).when().post(PROJECTS + "/" + cancelled + "/cancel");
		// Dự án 2 vào khảo sát sớm hơn dự án 1
		jdbcTemplate.update("UPDATE projects SET stage_entered_at = now() - interval '5 days' WHERE id = ?", second);

		as(saleA, "SALE").when().get(PROJECTS + "/board")
				.then().statusCode(200)
				.body("columns.stage", contains("SURVEY", "DESIGN", "QUOTATION", "CONTRACT", "PRODUCTION",
						"INSTALLATION", "HANDOVER"))
				.body("columns[0].count", equalTo(2))
				.body("columns[0].projects.id", contains((int) second, (int) first))
				.body("columns[1].count", equalTo(1))
				.body("columns[2].projects", hasSize(0))
				.body("cancelledCount", equalTo(1));
	}

	// ----- Hỗ trợ -----

	private io.restassured.response.Response move(long userId, String role, long id, String stage, String note) {
		Map<String, Object> body = new HashMap<>();
		body.put("stage", stage);
		body.put("note", note);
		return as(userId, role).body(body).when().post(PROJECTS + "/" + id + "/stage");
	}

	private long create(long userId, String role, Map<String, Object> body) {
		return as(userId, role).body(body).when().post(PROJECTS)
				.then().statusCode(201).extract().jsonPath().getLong("id");
	}

	private RequestSpecification as(long userId, String role) {
		return given().auth().oauth2(TestTokens.accessToken(jwtEncoder, jwtProperties, userId, role))
				.contentType(ContentType.JSON);
	}

	private long insertUser(String email, String fullName, String role) {
		return jdbcTemplate.queryForObject(
				"INSERT INTO users (email, password_hash, full_name, role) VALUES (?, 'x', ?, ?) RETURNING id",
				Long.class, email, fullName, role);
	}

	private long insertCustomer(String fullName, String phone, long ownerId) {
		return jdbcTemplate.queryForObject(
				"INSERT INTO customers (full_name, phone, source, owner_id) VALUES (?, ?, 'SHOWROOM', ?) RETURNING id",
				Long.class, fullName, phone, ownerId);
	}

	private static Map<String, Object> project(String name, long customerId) {
		Map<String, Object> body = new HashMap<>();
		body.put("name", name);
		body.put("customerId", customerId);
		return body;
	}

}
