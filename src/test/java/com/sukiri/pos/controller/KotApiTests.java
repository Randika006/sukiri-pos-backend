package com.sukiri.pos.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.sukiri.pos.entity.Ingredient;
import com.sukiri.pos.entity.Item;
import com.sukiri.pos.entity.RecipeLine;
import com.sukiri.pos.entity.Unit;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Each meal needs 10 g of chicken. The kottu also needs 2 eggs. Each test is rolled back, so nothing is printed. */
class KotApiTests extends OrderApiTestBase {

	private Ingredient egg;

	@BeforeEach
	void addStock() {
		egg = new Ingredient();
		egg.setName("Egg" + unique);
		egg.setUnit(Unit.PIECE);
		egg.setLowStockLevel(BigDecimal.ZERO);
		entityManager.persist(egg);
		entityManager.persist(new RecipeLine(entityManager.getReference(Item.class, kottu.getId()), egg,
				new BigDecimal("2")));
		entityManager.flush();
		setStock(ingredient, "1000", "1.505");
		setStock(egg, "10", "50");
	}

	private void setStock(Ingredient of, String quantity, String unitCost) {
		jdbc.update("UPDATE ingredient SET quantity = ?, avg_unit_cost = ? WHERE id = ?", quantity, unitCost,
				of.getId());
	}

	private String stock(Ingredient of) {
		return jdbc.queryForObject("SELECT quantity FROM ingredient WHERE id = ?", BigDecimal.class, of.getId())
			.stripTrailingZeros()
			.toPlainString();
	}

	private Reply sendToKitchen(Reply order) throws Exception {
		return send(post(order.path() + "/kots"), Map.of("requestKey", UUID.randomUUID()));
	}

	private Map<String, Object> cancelling(String reason, String adminPassword) {
		Map<String, Object> body = new HashMap<>();
		body.put("reason", reason);
		if (adminPassword != null) {
			body.put("approval", Map.of("username", admin.getUsername(), "password", adminPassword));
		}
		return body;
	}

	private List<Map<String, Object>> lines(Reply order) {
		return jdbc.queryForList("SELECT * FROM order_line WHERE order_id = ? ORDER BY id",
				order.<Integer>read("$.id"));
	}

	/** Acceptance scenario 3 */
	@Test
	void sendingDeductsTheRecipeAndPrintsATicket() throws Exception {
		Reply order = create("DINE_IN",
				Map.of("itemId", kottu.getId(), "quantity", 2, "notes", "Less spicy"), line(rice, 1))
			.expect(201);
		Reply sent = sendToKitchen(order).expect(200);

		assertThat(sent.<String>read("$.status")).isEqualTo("SENT");
		assertThat(sent.<List<String>>read("$.lines[*].status")).containsOnly("SENT");
		assertThat(stock(ingredient)).isEqualTo("970");
		assertThat(stock(egg)).isEqualTo("6");
		// 2 x (10 g at 1.505 + 2 eggs at 50.00) = 230.10, and 10 g at 1.505 = 15.05
		assertThat(lines(order)).extracting(row -> row.get("food_cost"))
			.containsExactly(new BigDecimal("230.10"), new BigDecimal("15.05"));
		assertThat(jdbc.queryForObject("SELECT food_cost FROM orders WHERE id = ?", BigDecimal.class,
				order.<Integer>read("$.id")))
			.isEqualTo("245.15");
		assertThat(sent.body()).doesNotContainIgnoringCase("cost");

		Reply tickets = read(order.path() + "/kots").expect(200);
		assertThat(tickets.<List<String>>read("$[*].type")).containsExactly("NEW");
		int number = tickets.read("$[0].id");
		String ticket = tickets.read("$[0].lastPrint.content");
		assertThat(ticket).contains("KITCHEN ORDER TICKET", "KOT: %04d".formatted(number),
				"Order: %06d".formatted(order.<Integer>read("$.id")), "Dine-in", "Table: 5", "By: Test Cashier",
				"2 x Chicken Kottu", "    * Less spicy", "1 x Seafood Fried Rice")
			.doesNotContain("Rs.", "1200", "1500", "ADDITIONAL", "REPRINT");
		assertThat(ticket.lines()).allSatisfy(line -> assertThat(line).hasSizeLessThanOrEqualTo(48));

		List<Map<String, Object>> movements = jdbc
			.queryForList("SELECT * FROM stock_movement WHERE ingredient_id = ?", ingredient.getId());
		assertThat(movements).singleElement().satisfies(movement -> {
			assertThat(movement.get("type")).isEqualTo("KOT_USAGE");
			assertThat((BigDecimal) movement.get("quantity_change")).isEqualByComparingTo("-30");
			assertThat((BigDecimal) movement.get("quantity_after")).isEqualByComparingTo("970");
			assertThat(movement.get("reason"))
				.isEqualTo("Order %06d, ticket %04d".formatted(order.<Integer>read("$.id"), number));
		});
	}

	/** The kitchen would not know where to bring the food (ORD-10). */
	@Test
	void aSentOrderKeepsATable() throws Exception {
		Reply order = sendToKitchen(create("DINE_IN", line(kottu, 1)).expect(201)).expect(200);

		Reply refused = send(patch(order.path()), Map.of("tableRef", " ")).expect(400, "VALIDATION_FAILED");
		assertThat(refused.<String>read("$.errors[0].field")).isEqualTo("tableRef");
		assertThat(read(order.path()).<String>read("$.tableRef")).isEqualTo("5");
		assertThat(send(patch(order.path()), Map.of("tableRef", "6")).expect(200).<String>read("$.tableRef"))
			.isEqualTo("6");

		Reply draft = create("DINE_IN", line(kottu, 1)).expect(201);
		send(patch(draft.path()), Map.of()).expect(200);
		Reply takeaway = sendToKitchen(create("TAKEAWAY", line(kottu, 1)).expect(201)).expect(200);
		send(patch(takeaway.path()), Map.of()).expect(200);
	}

	/** The kottu needs 2 eggs, and there are 10. */
	@Test
	void theMenuShowsWhatCannotBeMadeAnyMore() throws Exception {
		String item = "/api/items/" + kottu.getId();
		sendToKitchen(create("DINE_IN", line(kottu, 4)).expect(201)).expect(200);
		assertThat(read(item).<Boolean>read("$.inStock")).isTrue();

		setStock(egg, "1.999", "50");
		assertThat(read(item).<Boolean>read("$.inStock")).isFalse();
		Reply menu = send(get("/api/items").param("search", unique.strip()), null).expect(200);
		assertThat(menu.<List<String>>read("$.content[?(@.inStock == false)].name"))
			.containsExactly("Chicken Kottu" + unique);
	}

	/** Acceptance scenario 8 */
	@Test
	void laterItemsGoOnATicketOfTheirOwn() throws Exception {
		Reply order = create("DINE_IN", line(kottu, 1));
		sendToKitchen(order).expect(200);
		sendToKitchen(order).expect(409, "NOTHING_TO_SEND");
		send(post(order.path() + "/lines"),
				Map.of("requestKey", UUID.randomUUID(), "itemId", rice.getId(), "quantity", 1))
			.expect(200);
		sendToKitchen(order).expect(200);

		assertThat(stock(ingredient)).isEqualTo("980");
		assertThat(stock(egg)).isEqualTo("8");
		Reply tickets = read(order.path() + "/kots");
		assertThat(tickets.<List<String>>read("$[*].type")).containsExactly("NEW", "ADDITIONAL");
		assertThat(tickets.<String>read("$[1].lastPrint.content")).contains("*** ADDITIONAL ***", "Seafood")
			.doesNotContain("Kottu");
	}

	/** Acceptance scenario 7 */
	@Test
	void aShortageSendsNothing() throws Exception {
		setStock(egg, "3", "50");
		Reply order = create("DINE_IN", line(rice, 1), line(kottu, 2));

		Reply refused = sendToKitchen(order).expect(409, "INSUFFICIENT_STOCK");
		assertThat(refused.<List<String>>read("$.shortages[*].ingredient")).containsExactly("Egg" + unique);
		assertThat(refused.<List<String>>read("$.shortages[0].items")).containsExactly("Chicken Kottu" + unique);
		assertThat(refused.<String>read("$.detail")).contains("3 left, 4 needed");
		assertThat(stock(ingredient)).isEqualTo("1000");
		assertThat(stock(egg)).isEqualTo("3");
		assertThat(read(order.path() + "/kots").<List<?>>read("$")).isEmpty();
	}

	@Test
	void aRepeatedSendDeductsOnce() throws Exception {
		Reply order = create("DINE_IN", line(kottu, 1));
		Map<String, Object> request = Map.of("requestKey", UUID.randomUUID());

		send(post(order.path() + "/kots"), request).expect(200);
		send(post(order.path() + "/kots"), request).expect(200);
		assertThat(stock(ingredient)).isEqualTo("990");
		send(post(create("DINE_IN", line(rice, 1)).path() + "/kots"), request).expect(400, "VALIDATION_FAILED");
	}

	@Test
	void checksTheTableAndTheMenuAgain() throws Exception {
		Reply order = create("DINE_IN", line(kottu, 1));
		send(patch(order.path()), Map.of()).expect(200);
		Reply noTable = sendToKitchen(order).expect(400, "VALIDATION_FAILED");
		assertThat(noTable.<String>read("$.errors[0].field")).isEqualTo("tableRef");
		send(patch(order.path()), Map.of("tableRef", "Garden 2")).expect(200);

		jdbc.update("UPDATE item SET available = FALSE WHERE id = ?", kottu.getId());
		sendToKitchen(order).expect(409, "ITEM_NOT_SELLABLE");
		assertThat(stock(ingredient)).isEqualTo("1000");
		sendToKitchen(create("TAKEAWAY", line(rice, 1))).expect(200);
	}

	/** Acceptance scenario 5 */
	@Test
	void aReprintSaysSoAndLeavesStockAlone() throws Exception {
		Reply order = create("DINE_IN", line(kottu, 1));
		sendToKitchen(order).expect(200);
		int ticket = read(order.path() + "/kots").read("$[0].id");

		Reply reprint = send(post("/api/kots/" + ticket + "/reprint"), null).expect(200);
		assertThat(reprint.<String>read("$.heading")).isEqualTo("REPRINT");
		assertThat(reprint.<String>read("$.content")).contains("*** REPRINT ***", "KOT: %04d".formatted(ticket));
		assertThat(stock(ingredient)).isEqualTo("990");
		assertThat(read("/api/print-jobs/" + reprint.read("$.id")).expect(200).body()).isEqualTo(reprint.body());
		send(post("/api/kots/0/reprint"), null).expect(404, "NOT_FOUND");
	}

	@Test
	void laterCostChangesDoNotAlterTheFoodCost() throws Exception {
		Reply order = create("DINE_IN", line(rice, 1));
		sendToKitchen(order).expect(200);
		setStock(ingredient, "990", "9");
		send(put(order.linePath(0) + "/discount"), discount("PERCENT", "5", null, null)).expect(200);

		assertThat(lines(order).getFirst().get("food_cost")).isEqualTo(new BigDecimal("15.05"));
	}

	@Test
	void cancellingASentLineNeedsApproval() throws Exception {
		Reply order = specOrder();
		sendToKitchen(order).expect(200);
		String path = order.linePath(0) + "/cancel";

		send(post(path), cancelling(" ", PASSWORD)).expect(400, "VALIDATION_FAILED");
		send(post(path), cancelling("Changed their mind", null)).expect(403, "APPROVAL_REQUIRED");
		send(post(path), cancelling("Changed their mind", "wrong")).expect(403, "APPROVAL_REJECTED");
		Reply cancelled = send(post(path), cancelling("Changed their mind", PASSWORD)).expect(200);

		assertThat(cancelled.<List<String>>read("$.lines[*].status")).containsExactly("CANCELLED", "SENT");
		assertThat(cancelled.<String>read("$.grossSubtotal")).isEqualTo("1500.00");
		assertThat(stock(ingredient)).isEqualTo("970");
		Map<String, Object> line = lines(order).getFirst();
		assertThat(line).containsEntry("cancel_reason", "Changed their mind")
			.containsEntry("food_cost", new BigDecimal("230.10"));
		assertThat(line.get("cancelled_business_date")).isNotNull();
		assertThat(line.get("cancel_approval_id")).isNotNull();
		assertThat(jdbc.queryForObject("SELECT food_cost FROM orders WHERE id = ?", BigDecimal.class,
				order.<Integer>read("$.id")))
			.isEqualTo("15.05");

		Reply tickets = read(order.path() + "/kots");
		assertThat(tickets.<List<String>>read("$[*].type")).containsExactly("NEW", "CANCELLED");
		assertThat(tickets.<String>read("$[1].lastPrint.content")).contains("*** CANCELLED ***", "2 x Chicken Kottu")
			.doesNotContain("Seafood");
		// Again, as after a lost connection
		send(post(path), cancelling("Changed their mind", PASSWORD)).expect(200);
		assertThat(read(order.path() + "/kots").<List<?>>read("$")).hasSize(2);
	}

	@Test
	void cancellingASentOrderTellsTheKitchen() throws Exception {
		Reply order = specOrder();
		sendToKitchen(order).expect(200);
		send(post(order.path() + "/lines"),
				Map.of("requestKey", UUID.randomUUID(), "itemId", rice.getId(), "quantity", 3))
			.expect(200);

		send(post(order.path() + "/cancel"), Map.of()).expect(400, "VALIDATION_FAILED");
		send(post(order.path() + "/cancel"), cancelling("Left", null)).expect(403, "APPROVAL_REQUIRED");
		Reply cancelled = send(admin, post(order.path() + "/cancel"), cancelling("Left", null)).expect(200);

		assertThat(cancelled.<String>read("$.status")).isEqualTo("CANCELLED");
		assertThat(stock(ingredient)).isEqualTo("970");
		String ticket = read(order.path() + "/kots").read("$[1].lastPrint.content");
		assertThat(ticket).contains("*** CANCELLED ***", "2 x Chicken Kottu", "1 x Seafood").doesNotContain("3 x");
		sendToKitchen(order).expect(409, "INVALID_ORDER_STATUS");
	}

	@Test
	void aPendingLineIsRemovedInsteadOfCancelled() throws Exception {
		Reply order = specOrder();
		send(admin, post(order.linePath(0) + "/cancel"), cancelling("Test", null)).expect(409, "INVALID_ORDER_STATUS");
	}

}
