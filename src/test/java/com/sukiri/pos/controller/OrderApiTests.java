package com.sukiri.pos.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.sukiri.pos.TestUsers;
import com.sukiri.pos.entity.Category;
import com.sukiri.pos.entity.Customer;
import com.sukiri.pos.entity.Ingredient;
import com.sukiri.pos.entity.Item;
import com.sukiri.pos.entity.RecipeLine;
import com.sukiri.pos.entity.Role;
import com.sukiri.pos.entity.Unit;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.security.CurrentUser;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Sends requests as a cashier unless a test says otherwise. Uses the starting settings. Each test is rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OrderApiTests {

	private static final String ORDERS = "/api/orders";

	private static final String PASSWORD = "correct-horse";

	private final String unique = " " + UUID.randomUUID();

	@Autowired
	private MockMvc mvc;

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private JsonMapper json;

	@Autowired
	private PasswordEncoder encoder;

	@Autowired
	private Clock clock;

	private User cashier;

	private User admin;

	private Category category;

	private Ingredient ingredient;

	private Item kottu;

	private Item rice;

	@BeforeEach
	void addMenu() {
		cashier = TestUsers.create("Test Cashier", Role.CASHIER);
		admin = TestUsers.create("Test Admin", Role.ADMIN);
		admin.setPassword(encoder.encode(PASSWORD), false);
		entityManager.persist(cashier);
		entityManager.persist(admin);
		category = new Category();
		category.setName("Meals" + unique);
		entityManager.persist(category);
		ingredient = new Ingredient();
		ingredient.setName("Chicken" + unique);
		ingredient.setUnit(Unit.GRAM);
		ingredient.setLowStockLevel(BigDecimal.ZERO);
		entityManager.persist(ingredient);
		kottu = item("Chicken Kottu", "1200.00");
		rice = item("Seafood Fried Rice", "1500.00");
		entityManager.flush();
	}

	private Item item(String name, String price) {
		Item item = new Item();
		item.setCategory(category);
		item.setName(name + unique);
		item.setPrice(new BigDecimal(price));
		entityManager.persist(item);
		entityManager.persist(new RecipeLine(item, ingredient, BigDecimal.TEN));
		return item;
	}

	private record Reply(int status, String body) {

		<T> T read(String path) {
			return JsonPath.read(body, path);
		}

		String path() {
			return ORDERS + "/" + read("$.id");
		}

		String linePath(int index) {
			return path() + "/lines/" + read("$.lines[" + index + "].id");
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

	private Reply send(User user, MockHttpServletRequestBuilder request, Object body) throws Exception {
		// Start and end with an empty session, as separate requests would.
		entityManager.clear();
		if (body != null) {
			request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
		}
		MockHttpServletResponse response = mvc.perform(request.with(authentication(CurrentUser.authenticationOf(user))))
			.andReturn()
			.getResponse();
		entityManager.clear();
		return new Reply(response.getStatus(), response.getContentAsString());
	}

	private Reply send(MockHttpServletRequestBuilder request, Object body) throws Exception {
		return send(cashier, request, body);
	}

	private Reply read(String path) throws Exception {
		return send(get(path), null);
	}

	private static Map<String, Object> line(Item item, int quantity) {
		return Map.of("itemId", item.getId(), "quantity", quantity);
	}

	private Reply create(String type, Map<?, ?>... lines) throws Exception {
		return send(post(ORDERS),
				Map.of("requestKey", UUID.randomUUID(), "orderType", type, "tableRef", "5", "lines", lines));
	}

	/** The order in spec section 9.4, before its discount */
	private Reply specOrder() throws Exception {
		return create("DINE_IN", line(kottu, 2), line(rice, 1)).expect(201);
	}

	private Map<String, Object> discount(String type, String value, String reason, String adminPassword) {
		Map<String, Object> body = new HashMap<>(Map.of("type", type, "value", value));
		body.put("reason", reason);
		if (adminPassword != null) {
			body.put("approval", Map.of("username", admin.getUsername(), "password", adminPassword));
		}
		return body;
	}

	private void setting(String column, Object value) {
		jdbc.update("UPDATE settings SET " + column + " = ?", value);
	}

	@Test
	void totalsMatchTheExampleInTheSpec() throws Exception {
		Reply order = specOrder();
		assertThat(order.<String>read("$.status")).isEqualTo("DRAFT");
		assertThat(order.<String>read("$.tableRef")).isEqualTo("5");
		assertThat(order.<String>read("$.createdBy")).isEqualTo("Test Cashier");

		Reply discounted = send(put(order.path() + "/discount"), discount("PERCENT", "10", null, null)).expect(200);
		assertThat(discounted.<String>read("$.grossSubtotal")).isEqualTo("3900.00");
		assertThat(discounted.<String>read("$.discount.amount")).isEqualTo("390.00");
		assertThat(discounted.<String>read("$.netSubtotal")).isEqualTo("3510.00");
		assertThat(discounted.<String>read("$.serviceCharge")).isEqualTo("351.00");
		assertThat(discounted.<String>read("$.vat")).isEqualTo("694.98");
		assertThat(discounted.<String>read("$.total")).isEqualTo("4555.98");
		assertThat(read(order.path()).body()).isEqualTo(discounted.body());
		assertThat(discounted.body()).doesNotContainIgnoringCase("cost").doesNotContainIgnoringCase("profit");
	}

	@Test
	void takeawayHasNoTableAndNoServiceCharge() throws Exception {
		Reply order = create("TAKEAWAY", line(kottu, 1)).expect(201);

		assertThat(order.<String>read("$.tableRef")).isNull();
		assertThat(order.<String>read("$.serviceCharge")).isEqualTo("0.00");
		assertThat(order.<String>read("$.vat")).isEqualTo("216.00");
	}

	@Test
	void keepsTheRatesAndPricesItStartedWith() throws Exception {
		Reply order = specOrder();
		setting("vat_rate", 0);
		setting("service_charge_on_dine_in", false);
		jdbc.update("UPDATE item SET price = 9999, name = ? WHERE id = ?", "Renamed" + unique, kottu.getId());

		Reply changed = send(put(order.linePath(0)), Map.of("quantity", 1)).expect(200);
		assertThat(changed.<String>read("$.lines[0].itemName")).isEqualTo("Chicken Kottu" + unique);
		assertThat(changed.<String>read("$.netSubtotal")).isEqualTo("2700.00");
		assertThat(changed.<String>read("$.serviceCharge")).isEqualTo("270.00");
		assertThat(changed.<String>read("$.vat")).isEqualTo("534.60");
		assertThat(create("DINE_IN", line(rice, 1)).<String>read("$.total")).isEqualTo("1500.00");
	}

	@Test
	void changesLines() throws Exception {
		Reply order = create("DINE_IN", line(kottu, 1)).expect(201);
		Map<String, Object> newLine = Map.of("requestKey", UUID.randomUUID(), "itemId", rice.getId(), "quantity", 2,
				"notes", " less spicy ");

		Reply added = send(post(order.path() + "/lines"), newLine).expect(200);
		assertThat(added.<List<String>>read("$.lines[*].notes")).containsExactly(null, "less spicy");
		assertThat(added.<String>read("$.grossSubtotal")).isEqualTo("4200.00");
		// The same request again, as after a lost connection
		assertThat(send(post(order.path() + "/lines"), newLine).expect(200).body()).isEqualTo(added.body());

		Reply changed = send(put(added.linePath(1)), Map.of("quantity", 3, "notes", "")).expect(200);
		assertThat(changed.<String>read("$.lines[1].notes")).isNull();
		assertThat(changed.<String>read("$.lines[1].lineTotal")).isEqualTo("4500.00");

		Reply removed = send(delete(added.linePath(0)), null).expect(200);
		assertThat(removed.<List<?>>read("$.lines")).hasSize(1);
		assertThat(removed.<String>read("$.grossSubtotal")).isEqualTo("4500.00");
		send(delete(added.linePath(0)), null).expect(404, "NOT_FOUND");
	}

	@Test
	void repeatingACreateGivesTheSameOrder() throws Exception {
		Map<String, Object> request = Map.of("requestKey", UUID.randomUUID(), "orderType", "TAKEAWAY", "lines",
				List.of(line(kottu, 1)));

		Reply first = send(post(ORDERS), request).expect(201);
		assertThat(send(post(ORDERS), request).expect(201).path()).isEqualTo(first.path());
	}

	@Test
	void sellsOnlyItemsThatCanBeMade() throws Exception {
		Item noRecipe = new Item();
		noRecipe.setCategory(entityManager.getReference(Category.class, category.getId()));
		noRecipe.setName("No recipe" + unique);
		noRecipe.setPrice(BigDecimal.TEN);
		entityManager.persist(noRecipe);
		entityManager.flush();
		assertThat(create("DINE_IN", line(noRecipe, 1)).expect(409, "ITEM_NOT_SELLABLE").<String>read("$.detail"))
			.contains("no recipe");

		jdbc.update("UPDATE item SET available = FALSE WHERE id = ?", kottu.getId());
		assertThat(create("DINE_IN", line(kottu, 1)).expect(409, "ITEM_NOT_SELLABLE").<String>read("$.detail"))
			.contains("sold out");
		jdbc.update("UPDATE item SET active = FALSE WHERE id = ?", rice.getId());
		create("DINE_IN", line(rice, 1)).expect(409, "ITEM_NOT_SELLABLE");
	}

	/** Acceptance scenario 13 */
	@Test
	void aCashierNeedsApprovalAboveTheLimit() throws Exception {
		String path = specOrder().path() + "/discount";
		send(put(path), discount("PERCENT", "10", null, null)).expect(200);

		Reply noReason = send(put(path), discount("PERCENT", "15", null, null)).expect(400, "VALIDATION_FAILED");
		assertThat(noReason.<String>read("$.errors[0].field")).isEqualTo("reason");
		send(put(path), discount("PERCENT", "15", "Regular", null)).expect(403, "APPROVAL_REQUIRED");
		send(put(path), discount("PERCENT", "15", "Regular", "wrong")).expect(403, "APPROVAL_REJECTED");
		assertThat(read(path.replace("/discount", "")).<String>read("$.discount.value")).isEqualTo("10.00");

		Reply approved = send(put(path), discount("PERCENT", "15", "Regular", PASSWORD)).expect(200);
		assertThat(approved.<String>read("$.discount.givenBy")).isEqualTo("Test Cashier");
		assertThat(approved.<String>read("$.discount.approvedBy")).isEqualTo("Test Admin");
		Map<String, Object> approval = jdbc.queryForMap("SELECT * FROM approval WHERE order_id = ?",
				approved.<Integer>read("$.id"));
		assertThat(approval).containsEntry("action", "DISCOUNT")
			.containsEntry("reason", "Regular")
			.containsEntry("requested_by", cashier.getId())
			.containsEntry("approved_by", admin.getId());

		// Making it smaller needs no approval, but making it larger again does.
		send(put(path), discount("PERCENT", "12", null, null)).expect(200);
		send(put(path), discount("PERCENT", "15", "Again", null)).expect(403, "APPROVAL_REQUIRED");
	}

	@Test
	void severalSmallDiscountsCountTogether() throws Exception {
		Reply order = specOrder();
		send(put(order.linePath(0) + "/discount"), discount("PERCENT", "10", null, null)).expect(200);

		send(put(order.path() + "/discount"), discount("PERCENT", "8", "Regular", null)).expect(403,
				"APPROVAL_REQUIRED");
		send(put(order.path() + "/discount"), discount("PERCENT", "3", null, null)).expect(200);
	}

	@Test
	void aSmallerOrderCannotHideALargeDiscount() throws Exception {
		Reply order = specOrder();
		send(put(order.path() + "/discount"), discount("AMOUNT", "390", null, null)).expect(200);

		send(delete(order.linePath(0)), null).expect(403, "APPROVAL_REQUIRED");
		Reply approved = send(delete(order.linePath(0)),
				Map.of("approval", Map.of("username", admin.getUsername(), "password", PASSWORD)))
			.expect(200);
		assertThat(approved.<String>read("$.discount.amount")).isEqualTo("390.00");
		assertThat(approved.<String>read("$.netSubtotal")).isEqualTo("1110.00");
		// This much is approved now, so notes can still change.
		send(put(order.linePath(1)), Map.of("quantity", 1, "notes", "No prawns")).expect(200);
	}

	@Test
	void anAdminNeedsOnlyAReason() throws Exception {
		String path = specOrder().path() + "/discount";
		send(admin, put(path), discount("PERCENT", "50", null, null)).expect(400, "VALIDATION_FAILED");
		Reply given = send(admin, put(path), discount("PERCENT", "50", "Owner's guest", null)).expect(200);
		assertThat(given.<String>read("$.discount.approvedBy")).isEqualTo("Test Admin");
	}

	@Test
	void recordsAndRemovesDiscounts() throws Exception {
		Reply order = specOrder();
		String path = order.linePath(1) + "/discount";
		Reply given = send(put(path), discount("AMOUNT", "150.5", "Late", null)).expect(200);
		assertThat(given.<String>read("$.lines[1].discount.amount")).isEqualTo("150.50");
		assertThat(given.<String>read("$.lines[1].lineTotal")).isEqualTo("1349.50");
		assertThat(given.<String>read("$.lineDiscountTotal")).isEqualTo("150.50");

		Reply removed = send(put(path), Map.of()).expect(200);
		assertThat(removed.<Object>read("$.lines[1].discount")).isNull();
		assertThat(removed.<String>read("$.netSubtotal")).isEqualTo("3900.00");

		List<Map<String, Object>> entries = jdbc.queryForList(
				"SELECT * FROM audit_log WHERE entity_type = 'ORDER' AND entity_id = ? ORDER BY id",
				order.<Integer>read("$.id"));
		assertThat(entries).extracting(entry -> entry.get("action"))
			.containsExactly("DISCOUNT_CHANGED", "DISCOUNT_CHANGED");
		assertThat((String) entries.get(0).get("after_value")).contains("\"amount\":\"150.50\"").contains("Late");
	}

	@ParameterizedTest
	@CsvSource({ "PERCENT, 100.01", "PERCENT, 0", "PERCENT, -5", "AMOUNT, 3900.01", "AMOUNT, 1.234", "PERCENT, ",
			", 10" })
	void refusesDiscountsThatMakeNoSense(String type, String value) throws Exception {
		Map<String, Object> body = new HashMap<>();
		body.put("type", type);
		body.put("value", value);
		body.put("reason", "Test");
		send(admin, put(specOrder().path() + "/discount"), body).expect(400, "VALIDATION_FAILED");
	}

	@Test
	void refusesLinesThatAreNotValid() throws Exception {
		create("DINE_IN").expect(400, "VALIDATION_FAILED");
		create("DINE_IN", line(kottu, 0)).expect(400, "VALIDATION_FAILED");
		create("DINE_IN", line(kottu, 1000)).expect(400, "VALIDATION_FAILED");
		create("DINE_IN", Map.of("itemId", kottu.getId(), "quantity", 1, "notes", "සැර අඩු")).expect(400,
				"VALIDATION_FAILED");
		create("DINE_IN", Map.of("itemId", 0, "quantity", 1)).expect(400, "VALIDATION_FAILED");
		jdbc.update("UPDATE item SET price = 9999999999 WHERE id = ?", kottu.getId());
		create("DINE_IN", line(kottu, 2)).expect(400, "VALIDATION_FAILED");
	}

	@Test
	void aCancelledDraftCannotChange() throws Exception {
		Reply order = specOrder();
		Reply cancelled = send(post(order.path() + "/cancel"), Map.of("reason", "Left")).expect(200);
		assertThat(cancelled.<String>read("$.status")).isEqualTo("CANCELLED");
		assertThat(cancelled.<String>read("$.cancelReason")).isEqualTo("Left");
		send(post(order.path() + "/cancel"), Map.of()).expect(200);

		send(put(order.linePath(0)), Map.of("quantity", 1)).expect(409, "INVALID_ORDER_STATUS");
		send(put(order.path() + "/discount"), Map.of()).expect(409, "INVALID_ORDER_STATUS");
		send(patch(order.path()), Map.of("tableRef", "6")).expect(409, "INVALID_ORDER_STATUS");
	}

	@Test
	void linesAlreadySentAreFixed() throws Exception {
		Reply order = specOrder();
		jdbc.update("UPDATE orders SET status = 'SENT' WHERE id = ?", order.<Integer>read("$.id"));
		jdbc.update("UPDATE order_line SET status = 'SENT' WHERE order_id = ?", order.<Integer>read("$.id"));

		send(put(order.linePath(0)), Map.of("quantity", 1)).expect(409, "INVALID_ORDER_STATUS");
		send(delete(order.linePath(0)), null).expect(409, "INVALID_ORDER_STATUS");
		send(post(order.path() + "/cancel"), Map.of()).expect(409, "INVALID_ORDER_STATUS");
		send(put(order.linePath(0) + "/discount"), discount("PERCENT", "5", null, null)).expect(200);
		send(post(order.path() + "/lines"),
				Map.of("requestKey", UUID.randomUUID(), "itemId", rice.getId(), "quantity", 1))
			.expect(200);
	}

	@Test
	void findsOrders() throws Exception {
		int id = specOrder().read("$.id");
		LocalDate today = LocalDate.now(clock);

		Reply byNumber = read(ORDERS + "?number=%06d".formatted(id)).expect(200);
		assertThat(byNumber.<List<Integer>>read("$.content[*].id")).containsExactly(id);
		assertThat(byNumber.<Boolean>read("$.content[0].overdue")).isFalse();
		assertThat(read(ORDERS + "?number=" + id + "&date=" + today).<Integer>read("$.totalElements")).isEqualTo(1);
		assertThat(read(ORDERS + "?number=" + id + "&date=" + today.minusDays(1)).<Integer>read("$.totalElements"))
			.isZero();
		assertThat(read(ORDERS + "?number=" + id + "&open=true").<Integer>read("$.totalElements")).isEqualTo(1);
		assertThat(read(ORDERS + "?number=" + id + "&status=PAID").<Integer>read("$.totalElements")).isZero();

		// Still open from an earlier day (ORD-08)
		jdbc.update("UPDATE orders SET created_at = created_at - INTERVAL 1 DAY WHERE id = ?", id);
		assertThat(read(ORDERS + "?number=" + id).<Boolean>read("$.content[0].overdue")).isTrue();
		read(ORDERS + "?status=NOPE").expect(400, "VALIDATION_FAILED");
	}

	@Test
	void showsWhatACustomerOrderedAndSpent() throws Exception {
		Customer nimal = new Customer();
		nimal.setName("Nimal");
		nimal.setPhone("+947" + ThreadLocalRandom.current().nextInt(10_000_000, 100_000_000));
		entityManager.persist(nimal);
		entityManager.flush();
		Reply paid = specOrder();
		Reply open = create("TAKEAWAY", line(kottu, 1));
		for (Reply order : List.of(paid, open)) {
			Reply linked = send(patch(order.path()), Map.of("tableRef", "7", "customerId", nimal.getId())).expect(200);
			assertThat(linked.<String>read("$.customer.name")).isEqualTo("Nimal");
		}
		jdbc.update("UPDATE orders SET status = 'PAID' WHERE id = ?", paid.<Integer>read("$.id"));

		Reply history = read("/api/customers/" + nimal.getId() + "/orders").expect(200);
		assertThat(history.<String>read("$.totalSpent")).isEqualTo(paid.<String>read("$.total"));
		assertThat(history.<List<Integer>>read("$.orders.content[*].id")).containsExactly(open.read("$.id"),
				paid.<Integer>read("$.id"));
		read("/api/customers/0/orders").expect(404, "NOT_FOUND");

		assertThat(send(patch(open.path()), Map.of()).expect(200).<Object>read("$.customer")).isNull();
		jdbc.update("UPDATE customer SET active = FALSE WHERE id = ?", nimal.getId());
		send(patch(open.path()), Map.of("customerId", nimal.getId())).expect(400, "VALIDATION_FAILED");
	}

}
