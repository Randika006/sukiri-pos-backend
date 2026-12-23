package com.sukiri.pos.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.sukiri.pos.TestUsers;
import com.sukiri.pos.entity.Role;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.security.CurrentUser;
import jakarta.persistence.EntityManager;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Each test starts from the migration's values and is rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SettingsApiTests {

	private static final String SETTINGS = "/api/settings";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private JsonMapper json;

	private User admin;

	private User cashier;

	@BeforeEach
	void addUsers() {
		admin = TestUsers.create("Test Admin", Role.ADMIN);
		cashier = TestUsers.create("Test Cashier", Role.CASHIER);
		entityManager.persist(admin);
		entityManager.persist(cashier);
		entityManager.flush();
	}

	private record Reply(int status, String body) {

		<T> T read(String path) {
			return JsonPath.read(body, path);
		}

		Reply expect(int expected) {
			assertThat(status).as(body).isEqualTo(expected);
			return this;
		}

		Reply expect(int expected, String code) {
			expect(expected);
			assertThat(this.<String>read("$.code")).isEqualTo(code);
			return this;
		}

	}

	private Reply send(User user, MockHttpServletRequestBuilder request) throws Exception {
		// Start and end with an empty session, as separate requests would.
		entityManager.clear();
		if (user != null) {
			request.with(authentication(CurrentUser.authenticationOf(user)));
		}
		MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
		entityManager.flush();
		entityManager.clear();
		return new Reply(response.getStatus(), response.getContentAsString());
	}

	private Reply sendJson(User user, MockHttpServletRequestBuilder request, Object body) throws Exception {
		return send(user, request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
	}

	/** The current settings with some of them replaced */
	private Map<String, Object> changed(Map<String, ?> changes) throws Exception {
		Map<String, Object> body = new HashMap<>(send(admin, get(SETTINGS)).expect(200).<Map<String, Object>>read("$"));
		body.putAll(changes);
		return body;
	}

	private Reply save(Map<String, ?> changes) throws Exception {
		return sendJson(admin, put(SETTINGS), changed(changes));
	}

	private List<Map<String, Object>> auditEntries() {
		return jdbc.queryForList("SELECT * FROM audit_log WHERE entity_type = 'SETTINGS' AND user_id = ?",
				admin.getId());
	}

	@Test
	void allStaffCanReadTheStartingValues() throws Exception {
		Reply settings = send(cashier, get(SETTINGS)).expect(200);

		assertThat(settings.<String>read("$.businessName")).isEqualTo("Sukiri Hotel");
		assertThat(settings.<String>read("$.serviceChargeRate")).isEqualTo("10.00");
		assertThat(settings.<Boolean>read("$.serviceChargeOnDineIn")).isTrue();
		assertThat(settings.<Boolean>read("$.serviceChargeOnTakeaway")).isFalse();
		assertThat(settings.<Boolean>read("$.vatRegistered")).isTrue();
		assertThat(settings.<String>read("$.vatRate")).isEqualTo("18.00");
		assertThat(settings.<Boolean>read("$.pricesIncludeServiceCharge")).isFalse();
		assertThat(settings.<Boolean>read("$.pricesIncludeVat")).isFalse();
		assertThat(settings.<String>read("$.cashierDiscountLimit")).isEqualTo("10.00");
		assertThat(settings.<Boolean>read("$.ssclRegistered")).isFalse();
	}

	@Test
	void onlyAnAdminCanChangeThem() throws Exception {
		Map<String, Object> body = changed(Map.of("vatRate", "0"));

		sendJson(cashier, put(SETTINGS), body).expect(403, "FORBIDDEN");
		sendJson(null, put(SETTINGS), body).expect(401, "NOT_AUTHENTICATED");
		send(null, get(SETTINGS)).expect(401, "NOT_AUTHENTICATED");
		assertThat(send(admin, get(SETTINGS)).<String>read("$.vatRate")).isEqualTo("18.00");
	}

	@Test
	void savesAndRecordsChanges() throws Exception {
		Map<String, Object> firstCopy = changed(Map.of());
		Reply saved = save(Map.of("businessName", "  Sukiri Hotel, Kandy ", "address", "12 Main Street\r\nKandy", "phone",
				"+94 77 123 4567", "tin", "123456789", "vatRate", "15.5", "receiptFooter", " ")).expect(200);

		assertThat(saved.<String>read("$.businessName")).isEqualTo("Sukiri Hotel, Kandy");
		assertThat(saved.<String>read("$.address")).isEqualTo("12 Main Street\nKandy");
		assertThat(saved.<String>read("$.vatRate")).isEqualTo("15.50");
		assertThat(saved.<String>read("$.receiptFooter")).isNull();
		assertThat(send(cashier, get(SETTINGS)).body()).isEqualTo(saved.body());

		assertThat(auditEntries()).singleElement().satisfies(entry -> {
			assertThat(entry.get("action")).isEqualTo("SETTINGS_UPDATED");
			assertThat((String) entry.get("before_value")).contains("\"vatRate\":\"18.00\"");
			assertThat((String) entry.get("after_value")).contains("\"vatRate\":\"15.50\"");
		});
		sendJson(admin, put(SETTINGS), firstCopy).expect(409, "STALE_DATA");
	}

	@Test
	void savingWithoutAChangeIsNotRecorded() throws Exception {
		save(Map.of()).expect(200);
		assertThat(auditEntries()).isEmpty();
	}

	@ParameterizedTest
	@CsvSource({ "businessName, ' '", "businessName, සුකිරි", "phone, 12345", "phone, 0771234567890", "tin, 12345678",
			"tin, 12345678A", "vatRate, -1", "vatRate, 100.01", "serviceChargeRate, 10.555", "cashierDiscountLimit, 101",
			"ssclRate, abc", "receiptFooter, ස්තුතියි" })
	void refusesValuesThatAreNotValid(String field, String value) throws Exception {
		save(Map.of(field, value)).expect(400, "VALIDATION_FAILED");
	}

	@Test
	void namesTheFieldThatIsWrong() throws Exception {
		Reply refused = save(Map.of("vatRate", "101")).expect(400);
		assertThat(refused.<List<String>>read("$.errors[*].field")).containsExactly("vatRate");
	}

	@Test
	void acceptsTheLimitsOfARate() throws Exception {
		save(Map.of("vatRate", "100", "serviceChargeRate", "0")).expect(200);
	}

	@Test
	void aSecondRowIsImpossible() {
		assertThatThrownBy(() -> jdbc.update("""
				INSERT INTO settings (business_name, service_charge_rate, service_charge_on_dine_in,
				    service_charge_on_takeaway, vat_registered, vat_rate, prices_include_service_charge,
				    prices_include_vat, cashier_discount_limit, sscl_registered, sscl_rate, sscl_liable_share,
				    created_at, updated_at, version)
				VALUES ('Second', 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, NOW(), NOW(), 0)"""))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("uk_settings_only_row");
	}

	private long create(String path, Map<String, ?> body) throws Exception {
		return ((Number) sendJson(admin, post(path), body).expect(201).read("$.id")).longValue();
	}

	private long ingredient() throws Exception {
		return create("/api/ingredients",
				Map.of("name", "Chicken " + UUID.randomUUID(), "unit", "GRAM", "lowStockLevel", "0"));
	}

	private Reply deliver(long ingredient) throws Exception {
		return sendJson(admin, post("/api/ingredients/" + ingredient + "/deliveries"), Map.of("requestKey",
				UUID.randomUUID(), "quantity", "1000", "costBeforeVat", "1000.00", "vatPaid", "180.00"))
			.expect(201);
	}

	/** REC-05 */
	@Test
	void marginLeavesOutChargesThatPricesInclude() throws Exception {
		long category = create("/api/categories", Map.of("name", "Kottu " + UUID.randomUUID(), "sortOrder", 1));
		long item = create("/api/items",
				Map.of("name", "Kottu " + UUID.randomUUID(), "categoryId", category, "price", "1298.00"));
		long chicken = ingredient();
		deliver(chicken);
		String recipe = "/api/items/" + item + "/recipe";
		sendJson(admin, put(recipe),
				Map.of("version", 0, "lines", List.of(Map.of("ingredientId", chicken, "quantity", "400"))))
			.expect(200);

		Reply added = send(admin, get(recipe)).expect(200);
		assertThat(added.<String>read("$.revenue")).isEqualTo("1298.00");
		assertThat(added.<String>read("$.estimatedProfit")).isEqualTo("898.00");

		// 1298.00 / (1.10 x 1.18) = 1000.00
		save(Map.of("pricesIncludeServiceCharge", true, "pricesIncludeVat", true)).expect(200);
		Reply included = send(admin, get(recipe)).expect(200);
		assertThat(included.<String>read("$.price")).isEqualTo("1298.00");
		assertThat(included.<String>read("$.revenue")).isEqualTo("1000.00");
		assertThat(included.<String>read("$.estimatedProfit")).isEqualTo("600.00");
		assertThat(included.<String>read("$.estimatedMarginPercent")).isEqualTo("60.00");

		// Neither charge applies, so nothing is taken out.
		save(Map.of("vatRegistered", false, "serviceChargeOnDineIn", false)).expect(200);
		assertThat(send(admin, get(recipe)).<String>read("$.revenue")).isEqualTo("1298.00");
	}

	/** Acceptance scenario 25 (STK-11) */
	@Test
	void supplierVatIsACostWhenNotVatRegistered() throws Exception {
		assertThat(deliver(ingredient()).<Boolean>read("$.delivery.vatReclaimable")).isTrue();
		save(Map.of("vatRegistered", false)).expect(200);

		long chicken = ingredient();
		assertThat(deliver(chicken).<Boolean>read("$.delivery.vatReclaimable")).isFalse();
		assertThat(send(admin, get("/api/ingredients/" + chicken)).<String>read("$.averageUnitCost"))
			.isEqualTo("1.180000");
	}

}
