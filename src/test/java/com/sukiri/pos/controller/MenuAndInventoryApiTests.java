package com.sukiri.pos.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.sukiri.pos.TestUsers;
import com.sukiri.pos.entity.Role;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.security.CurrentUser;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Each test runs in a transaction that is rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MenuAndInventoryApiTests {

	private final String unique = " " + UUID.randomUUID();

	@Autowired
	private MockMvc mvc;

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private JdbcTemplate jdbc;

	private User admin;

	@BeforeEach
	void addAdmin() {
		admin = TestUsers.create("Test Admin", Role.ADMIN);
		entityManager.persist(admin);
		entityManager.flush();
	}

	private record Reply(int status, String body, String location) {

		<T> T read(String path) {
			return JsonPath.read(body, path);
		}

		long id() {
			return ((Number) read("$.id")).longValue();
		}

		long version() {
			return ((Number) read("$.version")).longValue();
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
		MockHttpServletResponse response = mvc.perform(request.with(authentication(CurrentUser.authenticationOf(admin))))
			.andReturn()
			.getResponse();
		entityManager.flush();
		entityManager.clear();
		return new Reply(response.getStatus(), response.getContentAsString(), response.getHeader("Location"));
	}

	private Reply read(String path) throws Exception {
		return send(get(path));
	}

	private Reply create(String path, String json) throws Exception {
		return send(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private Reply change(String path, String json) throws Exception {
		return send(put(path).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private long category(String name) throws Exception {
		return create("/api/categories", "{\"name\":\"%s\",\"sortOrder\":1}".formatted(name + unique)).expect(201).id();
	}

	private Reply item(String name, long categoryId, String price) throws Exception {
		return create("/api/items", "{\"name\":\"%s\",\"categoryId\":%d,\"price\":\"%s\"}".formatted(name + unique,
				categoryId, price));
	}

	private long ingredient(String name, String unit, String lowStockLevel) throws Exception {
		return create("/api/ingredients", "{\"name\":\"%s\",\"unit\":\"%s\",\"lowStockLevel\":\"%s\"}"
			.formatted(name + unique, unit, lowStockLevel)).expect(201).id();
	}

	private Reply deliver(long ingredientId, String quantity, String cost, String vat, Boolean reclaimable)
			throws Exception {
		return create("/api/ingredients/" + ingredientId + "/deliveries",
				"{\"requestKey\":\"%s\",\"quantity\":\"%s\",\"costBeforeVat\":\"%s\",\"vatPaid\":\"%s\",\"vatReclaimable\":%s}"
					.formatted(UUID.randomUUID(), quantity, cost, vat, reclaimable));
	}

	private Reply waste(long ingredientId, String quantity, UUID key) throws Exception {
		return create("/api/ingredients/" + ingredientId + "/wastage",
				"{\"requestKey\":\"%s\",\"quantity\":\"%s\",\"reason\":\"Spoiled\"}".formatted(key, quantity));
	}

	private Reply adjust(long ingredientId, String change, String reason) throws Exception {
		return create("/api/ingredients/" + ingredientId + "/adjustments",
				"{\"requestKey\":\"%s\",\"quantityChange\":\"%s\",\"reason\":\"%s\"}".formatted(UUID.randomUUID(),
						change, reason));
	}

	private Reply recipe(long itemId, long version, String lines) throws Exception {
		return change("/api/items/" + itemId + "/recipe",
				"{\"version\":%d,\"lines\":[%s]}".formatted(version, lines));
	}

	private static String line(long ingredientId, String quantity) {
		return "{\"ingredientId\":%d,\"quantity\":\"%s\"}".formatted(ingredientId, quantity);
	}

	private String categoryJson(String name, boolean active, long version) {
		return "{\"name\":\"%s\",\"sortOrder\":2,\"active\":%s,\"version\":%d}".formatted(name + unique, active,
				version);
	}

	private String itemJson(String name, long categoryId, boolean active, long version) {
		return "{\"name\":\"%s\",\"categoryId\":%d,\"price\":\"1250.5\",\"available\":true,\"active\":%s,\"version\":%d}"
			.formatted(name + unique, categoryId, active, version);
	}

	private String ingredientJson(String name, String unit, boolean active, long version) {
		return "{\"name\":\"%s\",\"unit\":\"%s\",\"lowStockLevel\":\"5\",\"active\":%s,\"version\":%d}"
			.formatted(name + unique, unit, active, version);
	}

	@Test
	void managesCategories() throws Exception {
		Reply created = create("/api/categories", "{\"name\":\"  Kottu%s \",\"sortOrder\":1}".formatted(unique))
			.expect(201);
		String path = "/api/categories/" + created.id();
		assertThat(created.location()).isEqualTo(path);
		assertThat(created.<String>read("$.name")).isEqualTo("Kottu" + unique);

		Reply renamed = change(path, categoryJson("Kottu and Roti", true, created.version())).expect(200);
		assertThat(renamed.version()).isGreaterThan(created.version());
		change(path, categoryJson("Old copy", true, created.version())).expect(409, "STALE_DATA");

		change(path, categoryJson("Kottu and Roti", false, renamed.version())).expect(200);
		assertThat(read("/api/categories").<List<Integer>>read("$[*].id")).doesNotContain((int) created.id());
		assertThat(read("/api/categories?includeInactive=true").<List<Integer>>read("$[*].id"))
			.contains((int) created.id());
		read("/api/categories/0").expect(404, "NOT_FOUND");
	}

	@Test
	void namesAreUniqueAmongActiveRecordsOnly() throws Exception {
		long category = category("Kottu");
		create("/api/categories", "{\"name\":\"KOTTU%s\",\"sortOrder\":1}".formatted(unique)).expect(409,
				"DUPLICATE_NAME");
		Reply first = item("Chicken Kottu", category, "1200").expect(201);
		item("chicken kottu", category, "1200").expect(409, "DUPLICATE_NAME");

		change("/api/items/" + first.id(), itemJson("Chicken Kottu", category, false, first.version())).expect(200);
		item("Chicken Kottu", category, "1300").expect(201);
		change("/api/items/" + first.id(),
				itemJson("Chicken Kottu", category, true, read("/api/items/" + first.id()).version()))
			.expect(409, "DUPLICATE_NAME");
	}

	@Test
	void keepsACategoryThatHasActiveItems() throws Exception {
		long category = category("Beverages");
		Reply item = item("Water", category, "100").expect(201);
		change("/api/categories/" + category, categoryJson("Beverages", false, 0)).expect(409, "CATEGORY_IN_USE");

		change("/api/items/" + item.id(), itemJson("Water", category, false, item.version())).expect(200);
		change("/api/categories/" + category, categoryJson("Beverages", false, 0)).expect(200);
		Reply refused = item("Soda", category, "100").expect(400, "VALIDATION_FAILED");
		assertThat(refused.<String>read("$.errors[0].field")).isEqualTo("categoryId");
	}

	@Test
	void managesItems() throws Exception {
		long category = category("Fried Rice");
		Reply created = item("Seafood Fried Rice", category, "1500").expect(201);
		String path = "/api/items/" + created.id();
		assertThat(created.location()).isEqualTo(path);
		assertThat(created.<String>read("$.price")).isEqualTo("1500.00");
		assertThat(created.<Boolean>read("$.hasRecipe")).isFalse();

		Reply updated = change(path, itemJson("Seafood Rice", category, true, created.version())).expect(200);
		assertThat(updated.<String>read("$.price")).isEqualTo("1250.50");
		change(path, itemJson("Old copy", category, true, created.version())).expect(409, "STALE_DATA");

		Reply soldOut = send(patch(path + "/availability").contentType(MediaType.APPLICATION_JSON)
			.content("{\"available\":false}")).expect(200);
		assertThat(soldOut.<Boolean>read("$.available")).isFalse();

		Reply found = read("/api/items?search=seafood&categoryId=" + category).expect(200);
		assertThat(found.<Integer>read("$.totalElements")).isEqualTo(1);
		assertThat(found.<String>read("$.content[0].categoryName")).isEqualTo("Fried Rice" + unique);
		assertThat(read("/api/items?search=%25&categoryId=" + category).<Integer>read("$.totalElements")).isZero();
	}

	@Test
	void validatesRequests() throws Exception {
		long category = category("Kottu");
		for (String price : List.of("0", "-5", "10.999", "12345678901")) {
			Reply refused = item("Bad price", category, price).expect(400, "VALIDATION_FAILED");
			assertThat(refused.<String>read("$.errors[0].field")).isEqualTo("price");
		}
		item("No category", 0, "100").expect(400, "VALIDATION_FAILED");
		create("/api/ingredients", "{\"name\":\"Rice\",\"unit\":\"BUCKET\",\"lowStockLevel\":\"1\"}").expect(400,
				"VALIDATION_FAILED");
		read("/api/items?size=101").expect(400, "VALIDATION_FAILED");
		read("/api/items/abc").expect(400, "VALIDATION_FAILED");
	}

	@Test
	void recipeShowsCostAndMargin() throws Exception {
		Reply item = item("Chicken Kottu", category("Kottu"), "1200").expect(201);
		long chicken = ingredient("Chicken", "GRAM", "1000");
		long egg = ingredient("Egg", "PIECE", "10");
		deliver(chicken, "10000", "15000.00", "0", null).expect(201);
		deliver(egg, "30", "1500.00", "0", null).expect(201);
		String path = "/api/items/" + item.id();
		assertThat(read(path + "/recipe").expect(200).<String>read("$.estimatedFoodCost")).isNull();

		// 150 g at Rs. 1.50 plus 2 eggs at Rs. 50.00 is Rs. 325.00
		Reply saved = recipe(item.id(), item.version(), line(chicken, "150") + "," + line(egg, "2")).expect(200);
		assertThat(saved.<String>read("$.estimatedFoodCost")).isEqualTo("325.00");
		assertThat(saved.<String>read("$.estimatedProfit")).isEqualTo("875.00");
		assertThat(saved.<String>read("$.estimatedMarginPercent")).isEqualTo("72.92");
		assertThat(saved.version()).isGreaterThan(item.version());
		assertThat(read(path).version()).isEqualTo(saved.version());
		assertThat(read(path).<Boolean>read("$.hasRecipe")).isTrue();
		recipe(item.id(), item.version(), line(egg, "1")).expect(409, "STALE_DATA");

		recipe(item.id(), saved.version(), line(egg, "3")).expect(200);
		Reply replaced = read(path + "/recipe");
		assertThat(replaced.<List<String>>read("$.lines[*].quantity")).containsExactly("3.000");
		assertThat(replaced.<List<Integer>>read("$.lines[*].ingredientId")).containsExactly((int) egg);
	}

	@Test
	void recordsPriceAndRecipeChanges() throws Exception {
		long category = category("Kottu");
		Reply item = item("Egg Kottu", category, "900").expect(201);
		Reply updated = change("/api/items/" + item.id(), itemJson("Egg Kottu", category, true, item.version()))
			.expect(200);
		recipe(item.id(), updated.version(), line(ingredient("Egg", "PIECE", "10"), "2")).expect(200);

		List<Map<String, Object>> entries = jdbc
			.queryForList("SELECT * FROM audit_log WHERE entity_type = 'ITEM' AND entity_id = ? ORDER BY id", item.id());
		assertThat(entries).extracting(entry -> entry.get("action")).containsExactly("ITEM_CREATED", "ITEM_UPDATED",
				"RECIPE_UPDATED");
		assertThat(entries).extracting(entry -> entry.get("user_id")).containsOnly(admin.getId());
		assertThat((String) entries.get(1).get("before_value")).contains("\"price\":\"900.00\"");
		assertThat((String) entries.get(1).get("after_value")).contains("\"price\":\"1250.50\"");
		assertThat((String) entries.get(2).get("after_value")).contains("\"quantity\":\"2.000\"");
	}

	@Test
	void refusesUnusableRecipes() throws Exception {
		Reply item = item("Egg Kottu", category("Kottu"), "900").expect(201);
		long egg = ingredient("Egg", "PIECE", "10");

		recipe(item.id(), item.version(), "").expect(400, "VALIDATION_FAILED");
		recipe(item.id(), item.version(), line(egg, "0")).expect(400, "VALIDATION_FAILED");
		recipe(item.id(), item.version(), line(0, "1")).expect(400, "VALIDATION_FAILED");
		recipe(item.id(), item.version(), line(egg, "1") + "," + line(egg, "2")).expect(400, "VALIDATION_FAILED");
	}

	@Test
	void keepsAnIngredientThatActiveItemsUse() throws Exception {
		long category = category("Kottu");
		Reply item = item("Egg Kottu", category, "900").expect(201);
		long egg = ingredient("Egg", "PIECE", "10");
		Reply recipe = recipe(item.id(), item.version(), line(egg, "2")).expect(200);

		Reply refused = change("/api/ingredients/" + egg, ingredientJson("Egg", "PIECE", false, 0)).expect(409,
				"INGREDIENT_IN_USE");
		assertThat(refused.<List<String>>read("$.items")).containsExactly("Egg Kottu" + unique);

		Reply inactive = change("/api/items/" + item.id(), itemJson("Egg Kottu", category, false, recipe.version()))
			.expect(200);
		change("/api/ingredients/" + egg, ingredientJson("Egg", "PIECE", false, 0)).expect(200);
		change("/api/items/" + item.id(), itemJson("Egg Kottu", category, true, inactive.version())).expect(400,
				"VALIDATION_FAILED");
	}

	@Test
	void deliveriesRaiseStockAndAverageCost() throws Exception {
		long rice = ingredient("Rice", "GRAM", "1000");
		deliver(rice, "10000", "3000.00", "0", null).expect(201);
		Reply second = deliver(rice, "5000", "1800.00", "0", null).expect(201);

		assertThat(second.<String>read("$.type")).isEqualTo("RECEIVED");
		assertThat(second.<String>read("$.quantityAfter")).isEqualTo("15000.000");
		assertThat(second.<String>read("$.unitCost")).isEqualTo("0.360000");
		Reply stock = read("/api/ingredients/" + rice);
		assertThat(stock.<String>read("$.quantity")).isEqualTo("15000.000");
		assertThat(stock.<String>read("$.averageUnitCost")).isEqualTo("0.320000");
	}

	@Test
	void vatIsACostOnlyWhenItCannotBeReclaimed() throws Exception {
		long reclaimed = ingredient("Oil", "MILLILITRE", "0");
		long notReclaimed = ingredient("Salt", "GRAM", "0");
		Reply delivery = deliver(reclaimed, "1000", "10000.00", "1800.00", null).expect(201);
		deliver(notReclaimed, "1000", "10000.00", "1800.00", false).expect(201);

		assertThat(delivery.<Boolean>read("$.delivery.vatReclaimable")).isTrue();
		assertThat(delivery.<String>read("$.delivery.vatPaid")).isEqualTo("1800.00");
		assertThat(read("/api/ingredients/" + reclaimed).<String>read("$.averageUnitCost")).isEqualTo("10.000000");
		assertThat(read("/api/ingredients/" + notReclaimed).<String>read("$.averageUnitCost")).isEqualTo("11.800000");
	}

	@Test
	void adjustmentsAndWastageNeverGoBelowZero() throws Exception {
		long chicken = ingredient("Chicken", "GRAM", "100");
		deliver(chicken, "200", "300.00", "0", null).expect(201);

		Reply refused = waste(chicken, "300", UUID.randomUUID()).expect(409, "INSUFFICIENT_STOCK");
		assertThat(refused.<String>read("$.detail"))
			.isEqualTo("Not enough stock. Chicken" + unique + ": 200 g left, 300 g needed.");
		assertThat(refused.<String>read("$.shortages[0].available")).isEqualTo("200.000");
		adjust(chicken, "-200.001", "Count").expect(409, "INSUFFICIENT_STOCK");

		waste(chicken, "50", UUID.randomUUID()).expect(201);
		adjust(chicken, "-150", "Count").expect(201);
		adjust(chicken, "25.5", "Found a pack").expect(201);
		adjust(chicken, "0", "Count").expect(400, "VALIDATION_FAILED");
		adjust(chicken, "1", " ").expect(400, "VALIDATION_FAILED");

		Reply history = read("/api/ingredients/" + chicken + "/movements").expect(200);
		assertThat(history.<List<String>>read("$.content[*].type")).containsExactly("ADJUSTMENT", "ADJUSTMENT",
				"WASTAGE", "RECEIVED");
		assertThat(history.<List<String>>read("$.content[*].quantityChange")).containsExactly("25.500", "-150.000",
				"-50.000", "200.000");
		assertThat(history.<String>read("$.content[0].reason")).isEqualTo("Found a pack");
		assertThat(history.<List<String>>read("$.content[*].createdBy")).containsOnly("Test Admin");
		assertThat(read("/api/ingredients/" + chicken).<String>read("$.averageUnitCost")).isEqualTo("1.500000");
	}

	@Test
	void repeatingARequestChangesStockOnce() throws Exception {
		long chicken = ingredient("Chicken", "GRAM", "100");
		deliver(chicken, "200", "300.00", "0", null).expect(201);
		UUID key = UUID.randomUUID();
		Reply first = waste(chicken, "150", key).expect(201);
		Reply repeated = waste(chicken, "150", key).expect(201);

		assertThat(repeated.id()).isEqualTo(first.id());
		assertThat(read("/api/ingredients/" + chicken).<String>read("$.quantity")).isEqualTo("50.000");
		waste(ingredient("Beef", "GRAM", "0"), "1", key).expect(400, "VALIDATION_FAILED");
	}

	@Test
	void stockChangesDoNotMakeAnOpenEditStale() throws Exception {
		long rice = ingredient("Rice", "GRAM", "1000");
		long version = read("/api/ingredients/" + rice).version();
		deliver(rice, "500", "100.00", "0", null).expect(201);

		Reply updated = change("/api/ingredients/" + rice, ingredientJson("Red Rice", "GRAM", true, version))
			.expect(200);
		assertThat(updated.<String>read("$.quantity")).isEqualTo("500.000");
		change("/api/ingredients/" + rice, ingredientJson("Rice", "GRAM", true, version)).expect(409, "STALE_DATA");
	}

	@Test
	void fixesTheUnitOnceStockHasMoved() throws Exception {
		long milk = ingredient("Milk", "GRAM", "0");
		Reply changed = change("/api/ingredients/" + milk, ingredientJson("Milk", "MILLILITRE", true, 0)).expect(200);
		deliver(milk, "10", "10.00", "0", null).expect(201);
		change("/api/ingredients/" + milk, ingredientJson("Milk", "GRAM", true, changed.version())).expect(409,
				"UNIT_LOCKED");
	}

	/** Acceptance scenario 15 */
	@Test
	void lowStockListsIngredientsAtTheirLevelAndEmptyOnesFirst() throws Exception {
		long atLevel = ingredient("At level", "GRAM", "100");
		long above = ingredient("Above", "GRAM", "100");
		long empty = ingredient("Empty", "GRAM", "1");
		deliver(atLevel, "100", "10.00", "0", null).expect(201);
		deliver(above, "100.001", "10.00", "0", null).expect(201);

		Reply report = read("/api/reports/low-stock").expect(200);
		assertThat(report.<List<Integer>>read("$[*].ingredientId")).containsSubsequence((int) empty, (int) atLevel)
			.doesNotContain((int) above);
		assertThat(report.body()).doesNotContainIgnoringCase("cost");
	}

}
