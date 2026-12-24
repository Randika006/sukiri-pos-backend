package com.sukiri.pos.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

/** Each test is rolled back, so nothing is printed. */
class BillingApiTests extends OrderApiTestBase {

	@Autowired
	private Clock businessClock;

	@BeforeEach
	void addStock() {
		jdbc.update("UPDATE ingredient SET quantity = 1000, avg_unit_cost = 1 WHERE id = ?", ingredient.getId());
	}

	private Reply openShift(String openingFloat) throws Exception {
		return send(post("/api/shifts"), Map.of("openingFloat", openingFloat)).expect(201);
	}

	private void sendToKitchen(Reply order) throws Exception {
		send(post(order.path() + "/kots"), Map.of("requestKey", UUID.randomUUID())).expect(200);
	}

	/** The order in spec section 9.4, with the kitchen and with its discount */
	private Reply sentSpecOrder() throws Exception {
		Reply order = specOrder();
		sendToKitchen(order);
		return send(put(order.path() + "/discount"), discount("PERCENT", "10", null, null)).expect(200);
	}

	private static Map<String, Object> cash(String expectedTotal, String received) {
		return Map.of("requestKey", UUID.randomUUID(), "method", "CASH", "expectedTotal", expectedTotal,
				"cashReceived", received);
	}

	private Reply pay(Reply order, Map<String, Object> payment) throws Exception {
		return send(post(order.path() + "/payment"), payment);
	}

	private Reply printBill(Reply order) throws Exception {
		return send(post(order.path() + "/bill/print"), null);
	}

	private String stock() {
		return jdbc
			.queryForObject("SELECT quantity FROM ingredient WHERE id = ?", BigDecimal.class, ingredient.getId())
			.stripTrailingZeros()
			.toPlainString();
	}

	/** Acceptance scenarios 1 and 4 */
	@Test
	void theBillMatchesTheExampleInTheSpec() throws Exception {
		jdbc.update("UPDATE settings SET address = ?, phone = ?, tin = ?", "12 Main Street\nKandy", "081 234 5678",
				"123456789");
		openShift("1000");
		Reply order = sentSpecOrder();
		String stockBefore = stock();

		Reply paid = pay(order, cash("4555.98", "5000")).expect(200);
		assertThat(paid.<String>read("$.status")).isEqualTo("PAID");
		assertThat(stock()).isEqualTo(stockBefore);
		assertThat(jdbc.queryForObject("SELECT business_date FROM orders WHERE id = ?", LocalDate.class,
				order.<Integer>read("$.id")))
			.isEqualTo(LocalDate.now(businessClock));

		Reply bill = read(order.path() + "/bill").expect(200);
		assertThat(bill.<String>read("$.payment.changeGiven")).isEqualTo("444.02");
		assertThat(bill.<String>read("$.lastPrint.heading")).isEqualTo("PAID");
		String text = bill.read("$.lastPrint.content");
		assertThat(text.lines().map(String::strip).map(line -> line.replaceAll(" {2,}", " "))).contains("Sukiri Hotel",
				"12 Main Street", "Kandy", "081 234 5678", "VAT No: 123456789", "Dine-in Table: 5",
				"Customer: Walk-in", "2 x Rs. 1,200.00 Rs. 2,400.00", "1 x Rs. 1,500.00 Rs. 1,500.00",
				"Gross subtotal Rs. 3,900.00", "Discount (10%) -Rs. 390.00", "Net subtotal Rs. 3,510.00",
				"Service charge 10% Rs. 351.00", "VAT 18% Rs. 694.98", "TOTAL Rs. 4,555.98", "Cash Rs. 5,000.00",
				"Change Rs. 444.02", "PAID", "Thank you! Come again.");
		assertThat(text).doesNotContain("Item discounts", "UNPAID", "Prices include", "***");
		assertThat(text.lines()).allSatisfy(line -> assertThat(line).hasSizeLessThanOrEqualTo(48));
	}

	@Test
	void marksEachPrint() throws Exception {
		openShift("0");
		Reply order = specOrder();
		assertThat(read(order.path() + "/bill").status()).isEqualTo(204);
		printBill(order).expect(409, "PENDING_LINES");
		sendToKitchen(order);

		Reply first = printBill(order).expect(200);
		int number = first.read("$.number");
		assertThat(first.<String>read("$.lastPrint.heading")).isEqualTo("UNPAID");
		assertThat(printBill(order).<String>read("$.lastPrint.heading")).isEqualTo("UNPAID");

		send(put(order.linePath(0) + "/discount"), discount("AMOUNT", "100", null, null)).expect(200);
		assertThat(read(order.path() + "/bill").<Boolean>read("$.outdated")).isTrue();
		Reply revised = printBill(order).expect(200);
		assertThat(revised.<Integer>read("$.number")).isEqualTo(number);
		assertThat(revised.<Boolean>read("$.outdated")).isFalse();
		assertThat(revised.<String>read("$.lastPrint.content")).contains("*** REVISED ***", "UNPAID", "Item discounts");

		pay(order, cash(revisedTotal(order), "9000")).expect(200);
		Reply copy = printBill(order).expect(200);
		assertThat(copy.<Integer>read("$.number")).isEqualTo(number);
		assertThat(copy.<String>read("$.lastPrint.content")).contains("*** COPY ***", "PAID").doesNotContain("UNPAID");
	}

	/** BILL-13 */
	@Test
	void aPreviewIsNotAPrint() throws Exception {
		openShift("0");
		Reply order = specOrder();
		String preview = order.path() + "/bill/preview";
		read(preview).expect(409, "PENDING_LINES");
		sendToKitchen(order);

		assertThat(read(preview).expect(200).<String>read("$.content")).contains("Bill: (not printed yet)", "UNPAID",
				"TOTAL");
		assertThat(read(order.path() + "/bill").status()).isEqualTo(204);

		Reply first = printBill(order).expect(200);
		assertThat(withoutTime(read(preview))).isEqualTo(withoutTime(first.<String>read("$.lastPrint.content")));
		send(put(order.linePath(0) + "/discount"), discount("AMOUNT", "100", null, null)).expect(200);
		assertThat(withoutTime(read(preview))).contains("*** REVISED ***");
		assertThat(printBill(order).<String>read("$.lastPrint.heading")).isEqualTo("REVISED");

		pay(order, cash(revisedTotal(order), "9000")).expect(200);
		assertThat(withoutTime(read(preview))).contains("*** COPY ***", "Cash");
		Reply cancelled = create("TAKEAWAY", line(kottu, 1)).expect(201);
		send(post(cancelled.path() + "/cancel"), Map.of()).expect(200);
		read(cancelled.path() + "/bill/preview").expect(409, "INVALID_ORDER_STATUS");
		read("/api/orders/0/bill/preview").expect(404, "NOT_FOUND");
	}

	private static String withoutTime(Reply preview) {
		return withoutTime(preview.expect(200).<String>read("$.content"));
	}

	private static String withoutTime(String bill) {
		return bill.replaceAll("\\d{2}:\\d{2}", "");
	}

	private String revisedTotal(Reply order) throws Exception {
		return read(order.path()).read("$.total");
	}

	/** Acceptance scenario 14 */
	@Test
	void anOldBillKeepsItsPrices() throws Exception {
		openShift("0");
		Reply order = sentSpecOrder();
		pay(order, cash("4555.98", "4555.98")).expect(200);
		jdbc.update("UPDATE item SET price = 9999, name = ? WHERE id = ?", "Renamed" + unique, kottu.getId());

		assertThat(printBill(order).<String>read("$.lastPrint.content")).contains("Chicken Kottu", "Rs. 1,200.00")
			.doesNotContain("9,999", "Renamed");
	}

	/** Acceptance scenario 22 */
	@Test
	void needsAnOpenShiftFromToday() throws Exception {
		Reply order = sentSpecOrder();
		pay(order, cash("4555.98", "5000")).expect(409, "NO_OPEN_SHIFT");

		Reply shift = openShift("0");
		jdbc.update("UPDATE cash_shift SET business_date = business_date - INTERVAL 1 DAY WHERE id = ?",
				shift.<Integer>read("$.id"));
		assertThat(pay(order, cash("4555.98", "5000")).expect(409, "NO_OPEN_SHIFT").<String>read("$.detail"))
			.contains("earlier day");
	}

	/** Acceptance scenario 21 */
	@Test
	void salesCountInTheShift() throws Exception {
		Reply shift = openShift("5000");
		String path = "/api/shifts/" + shift.read("$.id");
		pay(sentSpecOrder(), cash("4555.98", "5000")).expect(200);
		Map<String, Object> card = new HashMap<>(
				Map.of("requestKey", UUID.randomUUID(), "method", "CARD", "expectedTotal", "4555.98"));
		card.put("cardReference", "Slip 001234");
		Reply cardOrder = sentSpecOrder();
		pay(cardOrder, card).expect(200);
		assertThat(read(cardOrder.path() + "/bill").<String>read("$.lastPrint.content")).contains("Card", "Slip 001234")
			.doesNotContain("Change");
		send(post(path + "/movements"), Map.of("requestKey", UUID.randomUUID(), "type", "OUT", "amount", "500",
				"reason", "Gas"))
			.expect(200);
		assertThat(read(path).body()).doesNotContain("4555.98", "9055.98");

		Reply counted = send(post(path + "/close"), Map.of("countedCash", "9000")).expect(200);
		assertThat(counted.<String>read("$.result.cashSales")).isEqualTo("4555.98");
		assertThat(counted.<String>read("$.result.cardSales")).isEqualTo("4555.98");
		assertThat(counted.<String>read("$.result.expectedCash")).isEqualTo("9055.98");
		assertThat(counted.<String>read("$.result.difference")).isEqualTo("-55.98");
		pay(sentSpecOrder(), cash("4555.98", "5000")).expect(409, "NO_OPEN_SHIFT");
	}

	@Test
	void takesEachPaymentOnce() throws Exception {
		openShift("0");
		Reply order = sentSpecOrder();
		Map<String, Object> payment = cash("4555.98", "5000");

		pay(order, payment).expect(200);
		pay(order, payment).expect(200);
		pay(order, cash("4555.98", "5000")).expect(409, "INVALID_ORDER_STATUS");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payment WHERE order_id = ?", Integer.class,
				order.<Integer>read("$.id")))
			.isEqualTo(1);
		send(put(order.path() + "/discount"), Map.of()).expect(409, "INVALID_ORDER_STATUS");
		send(admin, post(order.path() + "/cancel"), Map.of("reason", "Test")).expect(409, "INVALID_ORDER_STATUS");
	}

	@Test
	void checksTheAmount() throws Exception {
		openShift("0");
		Reply order = sentSpecOrder();

		pay(order, cash("4000.00", "5000")).expect(409, "TOTAL_CHANGED");
		Reply tooLittle = pay(order, cash("4555.98", "4555.97")).expect(400, "VALIDATION_FAILED");
		assertThat(tooLittle.<String>read("$.errors[0].field")).isEqualTo("cashReceived");
		pay(order, Map.of("requestKey", UUID.randomUUID(), "method", "CASH", "expectedTotal", "4555.98")).expect(400,
				"VALIDATION_FAILED");
		assertThat(read(order.path()).<String>read("$.status")).isEqualTo("SENT");
	}

	private static Map<String, Object> andSend(Map<String, Object> payment) {
		Map<String, Object> both = new HashMap<>(payment);
		both.put("sendToKitchen", true);
		return both;
	}

	/** Acceptance scenario 27, PAY-10. 2 × 1,200 + 18% VAT, without service charge */
	@Test
	void aTakeawayCanBePaidAndSentTogether() throws Exception {
		openShift("0");
		Reply order = create("TAKEAWAY", line(kottu, 2)).expect(201);
		Map<String, Object> payment = andSend(cash("2832.00", "3000"));

		Reply paid = pay(order, payment).expect(200);
		assertThat(paid.<String>read("$.status")).isEqualTo("PAID");
		assertThat(paid.<String>read("$.lines[0].status")).isEqualTo("SENT");
		assertThat(stock()).isEqualTo("980");
		assertThat(jdbc.queryForObject("SELECT food_cost FROM orders WHERE id = ?", BigDecimal.class,
				order.<Integer>read("$.id")))
			.isEqualByComparingTo("20");
		pay(order, payment).expect(200);
		assertThat(stock()).isEqualTo("980");
		assertThat(read(order.path() + "/kots").<Integer>read("$.length()")).isEqualTo(1);
		assertThat(read(order.path() + "/bill").<String>read("$.payment.changeGiven")).isEqualTo("168.00");
	}

	@Test
	void payingAndSendingAddsOnlyWhatTheKitchenDoesNotHave() throws Exception {
		openShift("0");
		Reply order = create("TAKEAWAY", line(kottu, 1)).expect(201);
		sendToKitchen(order);
		Reply more = send(post(order.path() + "/lines"),
				Map.of("requestKey", UUID.randomUUID(), "itemId", rice.getId(), "quantity", 1))
			.expect(200);
		pay(order, andSend(cash(more.read("$.total"), "9000"))).expect(200);

		Reply tickets = read(order.path() + "/kots");
		assertThat(tickets.<Integer>read("$.length()")).isEqualTo(2);
		assertThat(tickets.<String>read("$[1].type")).isEqualTo("ADDITIONAL");
		assertThat(stock()).isEqualTo("980");

		// Another till may have sent it meanwhile.
		Reply sent = create("TAKEAWAY", line(kottu, 1)).expect(201);
		sendToKitchen(sent);
		pay(sent, andSend(cash(sent.read("$.total"), "9000"))).expect(200);
		assertThat(read(sent.path() + "/kots").<Integer>read("$.length()")).isEqualTo(1);
	}

	/** Acceptance scenario 27 */
	@Test
	void refusesToPayAndSendWhatCannotBeMade() throws Exception {
		openShift("0");
		Reply dineIn = create("DINE_IN", line(kottu, 1)).expect(201);
		pay(dineIn, andSend(cash(dineIn.read("$.total"), "9000"))).expect(409, "INVALID_ORDER_STATUS");

		Reply order = create("TAKEAWAY", line(kottu, 1)).expect(201);
		pay(order, andSend(cash("1.00", "9000"))).expect(409, "TOTAL_CHANGED");
		pay(order, andSend(cash(order.read("$.total"), "1"))).expect(400, "VALIDATION_FAILED");
		assertThat(stock()).isEqualTo("1000");
		jdbc.update("UPDATE ingredient SET quantity = 5 WHERE id = ?", ingredient.getId());
		pay(order, andSend(cash(order.read("$.total"), "9000"))).expect(409, "INSUFFICIENT_STOCK");
	}

	@Test
	void aFreeOrderCanBeClosed() throws Exception {
		openShift("0");
		Reply order = specOrder();
		sendToKitchen(order);
		send(admin, put(order.path() + "/discount"), discount("PERCENT", "100", "Owner's guest", null)).expect(200);
		pay(order, cash("0", "0")).expect(200);
	}

	@Test
	void cannotPayForWhatWasNotSentOrWasCancelled() throws Exception {
		openShift("0");
		Reply draft = specOrder();
		pay(draft, cash(draft.read("$.total"), "9000")).expect(409, "PENDING_LINES");

		Reply order = create("DINE_IN", line(rice, 1));
		sendToKitchen(order);
		send(admin, post(order.linePath(0) + "/cancel"), Map.of("reason", "Test")).expect(200);
		pay(order, cash("0", "0")).expect(409, "INVALID_ORDER_STATUS");
		send(admin, post(order.path() + "/cancel"), Map.of("reason", "Test")).expect(200);
		printBill(order).expect(409, "INVALID_ORDER_STATUS");
	}

	@ParameterizedTest
	@ValueSource(strings = { "4111111111111111", "4111 1111 1111 1111", "Card 4111-1111-1111-1111" })
	void neverStoresACardNumber(String reference) throws Exception {
		openShift("0");
		pay(sentSpecOrder(), Map.of("requestKey", UUID.randomUUID(), "method", "CARD", "expectedTotal", "4555.98",
				"cardReference", reference))
			.expect(400, "VALIDATION_FAILED");
	}

	/** Acceptance scenarios 17, 18 and 25 */
	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			DINE_IN  | prices_include_service_charge = 1, prices_include_vat = 1 | Rs. 3,510.00 | Prices include service charge and VAT.
			TAKEAWAY | prices_include_vat = 0                                    | Rs. 4,141.80 | VAT 18%
			DINE_IN  | vat_registered = 0, tin = '123456789'                     | Rs. 3,861.00 | Service charge 10%""")
	void followsTheSettings(String type, String settings, String total, String shown) throws Exception {
		jdbc.update("UPDATE settings SET " + settings);
		Reply order = create(type, line(kottu, 2), line(rice, 1)).expect(201);
		sendToKitchen(order);
		send(put(order.path() + "/discount"), discount("PERCENT", "10", null, null)).expect(200);

		String text = printBill(order).expect(200).read("$.lastPrint.content");
		assertThat(text).contains(shown).containsPattern("TOTAL +" + Pattern.quote(total));
		if (type.equals("TAKEAWAY")) {
			assertThat(text).doesNotContain("Service charge");
		}
		if (settings.contains("vat_registered = 0")) {
			assertThat(text).doesNotContain("VAT");
		}
	}

	@Test
	void billNumbersFollowEachOther() throws Exception {
		Reply first = sentSpecOrder();
		Reply second = sentSpecOrder();
		int number = printBill(first).read("$.number");
		assertThat(printBill(second).<Integer>read("$.number")).isEqualTo(number + 1);
	}

}
