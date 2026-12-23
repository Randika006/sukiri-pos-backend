package com.sukiri.pos.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.sukiri.pos.TestUsers;
import com.sukiri.pos.entity.Category;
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
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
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

/** A small menu, a cashier and an admin. Requests are sent as the cashier unless a test says otherwise. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
abstract class OrderApiTestBase {

	static final String ORDERS = "/api/orders";

	static final String PASSWORD = "correct-horse";

	final String unique = " " + UUID.randomUUID();

	@Autowired
	MockMvc mvc;

	@Autowired
	EntityManager entityManager;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	JsonMapper json;

	@Autowired
	PasswordEncoder encoder;

	@Autowired
	Clock clock;

	User cashier;

	User admin;

	Category category;

	Ingredient ingredient;

	Item kottu;

	Item rice;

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

	Item item(String name, String price) {
		Item item = new Item();
		item.setCategory(category);
		item.setName(name + unique);
		item.setPrice(new BigDecimal(price));
		entityManager.persist(item);
		entityManager.persist(new RecipeLine(item, ingredient, BigDecimal.TEN));
		return item;
	}

	record Reply(int status, String body) {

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

	Reply send(User user, MockHttpServletRequestBuilder request, Object body) throws Exception {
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

	Reply send(MockHttpServletRequestBuilder request, Object body) throws Exception {
		return send(cashier, request, body);
	}

	Reply read(String path) throws Exception {
		return send(get(path), null);
	}

	static Map<String, Object> line(Item item, int quantity) {
		return Map.of("itemId", item.getId(), "quantity", quantity);
	}

	Reply create(String type, Map<?, ?>... lines) throws Exception {
		return send(post(ORDERS),
				Map.of("requestKey", UUID.randomUUID(), "orderType", type, "tableRef", "5", "lines", lines));
	}

	/** The order in spec section 9.4, before its discount */
	Reply specOrder() throws Exception {
		return create("DINE_IN", line(kottu, 2), line(rice, 1)).expect(201);
	}

	Map<String, Object> discount(String type, String value, String reason, String adminPassword) {
		Map<String, Object> body = new HashMap<>(Map.of("type", type, "value", value));
		body.put("reason", reason);
		if (adminPassword != null) {
			body.put("approval", Map.of("username", admin.getUsername(), "password", adminPassword));
		}
		return body;
	}

	void setting(String column, Object value) {
		jdbc.update("UPDATE settings SET " + column + " = ?", value);
	}

}
