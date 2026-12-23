package com.sukiri.pos.controller;

import static org.assertj.core.api.Assertions.assertThat;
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
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Sends every request as a cashier. Each test is rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CustomerApiTests {

	private static final String CUSTOMERS = "/api/customers";

	private final String unique = UUID.randomUUID().toString();

	/** Nine digits after the leading 0 */
	private final String number = "7" + ThreadLocalRandom.current().nextInt(10_000_000, 100_000_000);

	@Autowired
	private MockMvc mvc;

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private JsonMapper json;

	private User cashier;

	@BeforeEach
	void addCashier() {
		cashier = TestUsers.create("Test Cashier", Role.CASHIER);
		entityManager.persist(cashier);
		entityManager.flush();
	}

	private record Reply(int status, String body) {

		<T> T read(String path) {
			return JsonPath.read(body, path);
		}

		String path() {
			return CUSTOMERS + "/" + read("$.id");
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

	private Reply send(MockHttpServletRequestBuilder request) throws Exception {
		// Start and end with an empty session, as separate requests would.
		entityManager.clear();
		MockHttpServletResponse response = mvc
			.perform(request.with(authentication(CurrentUser.authenticationOf(cashier))))
			.andReturn()
			.getResponse();
		entityManager.flush();
		entityManager.clear();
		return new Reply(response.getStatus(), response.getContentAsString());
	}

	private Reply create(Map<String, ?> customer) throws Exception {
		return send(post(CUSTOMERS).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(customer)));
	}

	private Reply create(String name, String phone) throws Exception {
		return create(Map.of("name", name + " " + unique, "phone", phone));
	}

	/** Saves the customer as read before, with some details replaced */
	private Reply change(Reply customer, Map<String, ?> changes) throws Exception {
		Map<String, Object> body = new HashMap<>(customer.<Map<String, Object>>read("$"));
		body.putAll(changes);
		return send(put(customer.path()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
	}

	private List<Object> search(String search) throws Exception {
		return send(get(CUSTOMERS).param("search", search)).expect(200).read("$.content[*].id");
	}

	@Test
	void aCashierCanAddAndEditCustomers() throws Exception {
		Reply created = create(Map.of("name", " Nimal ", "phone", "0" + number, "email", " ", "address",
				"12 Main Street\r\nKandy", "tin", "123456789", "notes", "Likes it spicy"))
			.expect(201);

		assertThat(created.<String>read("$.name")).isEqualTo("Nimal");
		assertThat(created.<String>read("$.phone")).isEqualTo("+94" + number);
		assertThat(created.<String>read("$.email")).isNull();
		assertThat(created.<String>read("$.address")).isEqualTo("12 Main Street\nKandy");
		assertThat(created.<Boolean>read("$.active")).isTrue();
		assertThat(send(get(created.path())).expect(200).body()).isEqualTo(created.body());

		Reply changed = change(created, Map.of("name", "නිමල්", "email", "nimal@example.com")).expect(200);
		assertThat(changed.<String>read("$.name")).isEqualTo("නිමල්");
		change(created, Map.of("name", "Old copy")).expect(409, "STALE_DATA");
		send(get(CUSTOMERS + "/0")).expect(404, "NOT_FOUND");
	}

	@Test
	void needsALogin() throws Exception {
		assertThat(mvc.perform(get(CUSTOMERS)).andReturn().getResponse().getStatus()).isEqualTo(401);
	}

	@Test
	void aPhoneNumberBelongsToOneCustomer() throws Exception {
		Reply nimal = create("Nimal", "0" + number).expect(201);

		Reply refused = create("Kamal", "+94 " + number).expect(409, "DUPLICATE_PHONE");
		assertThat(refused.<String>read("$.errors[0].field")).isEqualTo("phone");
		assertThat(refused.<String>read("$.errors[0].message")).contains("already belongs to Nimal");

		// Keeping your own number is fine.
		Reply removed = change(nimal, Map.of("active", false)).expect(200);
		assertThat(create("Kamal", "0" + number).expect(409).<String>read("$.detail")).contains("who was removed");

		change(removed, Map.of("active", true)).expect(200);
	}

	@Test
	void findsByNameOrPhone() throws Exception {
		Object id = create("Nimal", "0" + number).expect(201).read("$.id");

		assertThat(search("NIMAL " + unique)).containsExactly(id);
		assertThat(search("0" + number)).containsExactly(id);
		assertThat(search("+94 " + number)).containsExactly(id);
		assertThat(search("0" + number.substring(0, 6))).contains(id);
		assertThat(search(number.substring(3))).contains(id);
		assertThat(search("Kamal " + unique)).isEmpty();
		assertThat(search("%")).isEmpty();
	}

	@Test
	void hidesRemovedCustomersUnlessAsked() throws Exception {
		Reply nimal = create("Nimal", "0" + number).expect(201);
		change(nimal, Map.of("active", false)).expect(200);

		assertThat(search(unique)).isEmpty();
		Reply all = send(get(CUSTOMERS).param("search", unique).param("includeInactive", "true")).expect(200);
		assertThat(all.<List<Boolean>>read("$.content[*].active")).containsExactly(false);
	}

	@ParameterizedTest
	@ValueSource(strings = { "\u200B", "\u3164", "\u00AD\u200D", "Nimal\u0007", "Nimal\nPerera", "Nimal\u202Elamin", "..." })
	void aNameCanBeSeen(String name) throws Exception {
		Reply refused = create(Map.of("name", name, "phone", "0" + number)).expect(400, "VALIDATION_FAILED");
		assertThat(refused.<List<String>>read("$.errors[*].field")).containsOnly("name");
	}

	/** Sinhala needs an invisible joiner inside some letters, as in Sri. */
	@ParameterizedTest
	@ValueSource(strings = { "ශ්\u200Dරී පෙරේරා", "முருகன்", "D'Silva & Sons (Pvt) Ltd.", "O’Brien-Perera" })
	void namesOfEveryLanguageAreFine(String name) throws Exception {
		assertThat(create(Map.of("name", name, "phone", "0" + number)).expect(201).<String>read("$.name"))
			.isEqualTo(name);
	}

	@Test
	void addressAndNotesHoldNoControlCharacters() throws Exception {
		for (String field : List.of("address", "notes")) {
			Reply refused = create(Map.of("name", "Nimal", "phone", "0" + number, field, "Line 1\nLine\u0000 2"))
				.expect(400, "VALIDATION_FAILED");
			assertThat(refused.<List<String>>read("$.errors[*].field")).containsOnly(field);
		}
	}

	@Test
	void pagesHaveALimit() throws Exception {
		send(get(CUSTOMERS).param("page", "2147483647").param("size", "100")).expect(400, "VALIDATION_FAILED");
		send(get(CUSTOMERS).param("page", "5000").param("size", "100")).expect(200);
	}

	@ParameterizedTest
	@CsvSource({ "name, ' '", "phone, ''", "phone, 12345", "phone, 0771234567890", "email, not-an-email", "tin, 12345" })
	void namesTheDetailThatIsNotValid(String field, String value) throws Exception {
		Map<String, String> customer = new HashMap<>(Map.of("name", "Nimal", "phone", "0" + number));
		customer.put(field, value);

		Reply refused = create(customer).expect(400, "VALIDATION_FAILED");
		assertThat(refused.<List<String>>read("$.errors[*].field")).containsOnly(field);
	}

}
