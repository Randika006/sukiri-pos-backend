package com.sukiri.pos.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.sukiri.pos.entity.User;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Uses a clock that the tests set. It starts at 23:50 in Sri Lanka. Each test is rolled back. */
class VoidApiTests extends OrderApiTestBase {

	/** 23 December 2026, 23:50 in Sri Lanka */
	private static final Instant BEFORE_MIDNIGHT = Instant.parse("2026-12-23T18:20:00Z");

	@TestConfiguration
	static class ClockConfiguration {

		@Bean
		@Primary
		SetClock setClock() {
			return new SetClock();
		}

	}

	static class SetClock extends Clock {

		private Instant now = BEFORE_MIDNIGHT;

		@Override
		public Instant instant() {
			return now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneId.of("Asia/Colombo");
		}

		@Override
		public Clock withZone(ZoneId zone) {
			throw new UnsupportedOperationException();
		}

	}

	@Autowired
	private SetClock setClock;

	@BeforeEach
	void prepare() {
		setClock.now = BEFORE_MIDNIGHT;
		jdbc.update("UPDATE ingredient SET quantity = 1000, avg_unit_cost = 1 WHERE id = ?", ingredient.getId());
	}

	private Reply openShift(User user, String openingFloat) throws Exception {
		return send(user, post("/api/shifts"), Map.of("openingFloat", openingFloat)).expect(201);
	}

	/** One Seafood Fried Rice to take away: Rs. 1,500.00 and Rs. 270.00 VAT */
	private Reply paidOrder(String method) throws Exception {
		Reply order = create("TAKEAWAY", line(rice, 1)).expect(201);
		send(post(order.path() + "/kots"), Map.of("requestKey", UUID.randomUUID())).expect(200);
		Map<String, Object> payment = new HashMap<>(
				Map.of("requestKey", UUID.randomUUID(), "method", method, "expectedTotal", "1770.00"));
		if (method.equals("CASH")) {
			payment.put("cashReceived", "2000");
		}
		return send(post(order.path() + "/payment"), payment).expect(200);
	}

	private Map<String, Object> voiding(String reason, String adminPassword) {
		Map<String, Object> body = new HashMap<>();
		body.put("requestKey", UUID.randomUUID());
		body.put("reason", reason);
		if (adminPassword != null) {
			body.put("approval", Map.of("username", admin.getUsername(), "password", adminPassword));
		}
		return body;
	}

	private Reply voidOrder(User user, Reply order, Map<String, Object> request) throws Exception {
		return send(user, post(order.path() + "/void"), request);
	}

	private String statusOf(Reply order) throws Exception {
		return read(order.path()).read("$.status");
	}

	/** Acceptance scenarios 9 and 10 */
	@Test
	void aCashierVoidsWithApproval() throws Exception {
		openShift(cashier, "0");
		Reply order = paidOrder("CASH");
		String stock = jdbc.queryForObject("SELECT quantity FROM ingredient WHERE id = ?", String.class,
				ingredient.getId());

		voidOrder(cashier, order, voiding("Wrong order", null)).expect(403, "APPROVAL_REQUIRED");
		voidOrder(cashier, order, voiding("Wrong order", "wrong")).expect(403, "APPROVAL_REJECTED");
		voidOrder(cashier, order, voiding(" ", PASSWORD)).expect(400, "VALIDATION_FAILED");
		assertThat(statusOf(order)).isEqualTo("PAID");

		Reply voided = voidOrder(cashier, order, voiding("Wrong order", PASSWORD)).expect(200);
		assertThat(voided.<String>read("$.status")).isEqualTo("VOIDED");
		assertThat(voided.<String>read("$.total")).isEqualTo("1770.00");
		assertThat(jdbc.queryForObject("SELECT quantity FROM ingredient WHERE id = ?", String.class,
				ingredient.getId()))
			.isEqualTo(stock);

		Reply bill = read(order.path() + "/bill").expect(200);
		assertThat(bill.<String>read("$.refund.amount")).isEqualTo("1770.00");
		assertThat(bill.<String>read("$.refund.method")).isEqualTo("CASH");
		assertThat(bill.<String>read("$.refund.reason")).isEqualTo("Wrong order");
		assertThat(bill.<String>read("$.refund.voidedBy")).isEqualTo("Test Cashier");
		assertThat(bill.<String>read("$.refund.approvedBy")).isEqualTo("Test Admin");
		assertThat(jdbc.queryForList(
				"SELECT action FROM audit_log WHERE entity_type = 'ORDER' AND entity_id = ?", String.class,
				order.<Integer>read("$.id")))
			.contains("ORDER_VOIDED");

		String print = send(post(order.path() + "/bill/print"), null).expect(200).read("$.lastPrint.content");
		assertThat(print).contains("*** VOID ***").doesNotContain("PAID");
	}

	/** Acceptance scenario 12 */
	@Test
	void midnightEndsTheChanceToVoid() throws Exception {
		openShift(cashier, "0");
		Reply order = paidOrder("CASH");
		Reply other = paidOrder("CASH");

		setClock.now = Instant.parse("2026-12-23T18:29:59Z");
		voidOrder(cashier, other, voiding("One second before midnight", PASSWORD)).expect(200);

		// 00:05 on the next day, with a new shift, and as an admin
		setClock.now = Instant.parse("2026-12-23T18:35:00Z");
		openShift(admin, "5000");
		voidOrder(admin, order, voiding("Too late", null)).expect(409, "VOID_WINDOW_CLOSED");
		voidOrder(cashier, order, voiding("Too late", null)).expect(409, "VOID_WINDOW_CLOSED");
		assertThat(statusOf(order)).isEqualTo("PAID");
	}

	/** Acceptance scenario 11 */
	@Test
	void yesterdaysOrderStays() throws Exception {
		openShift(cashier, "0");
		Reply order = paidOrder("CARD");
		setClock.now = Instant.parse("2026-12-24T06:00:00Z");
		openShift(admin, "5000");
		voidOrder(admin, order, voiding("Test", null)).expect(409, "VOID_WINDOW_CLOSED");
	}

	/** SHF-04 */
	@Test
	void theRefundComesOutOfTheShiftOfWhoeverVoids() throws Exception {
		Reply cashierShift = openShift(cashier, "100");
		Reply cash = paidOrder("CASH");
		Reply card = paidOrder("CARD");
		voidOrder(admin, cash, voiding("Test", null)).expect(409, "NO_OPEN_SHIFT");

		Reply adminShift = openShift(admin, "1769.99");
		Reply refused = voidOrder(admin, cash, voiding("Test", null)).expect(409, "NOT_ENOUGH_CASH");
		assertThat(refused.body()).doesNotContain("1769.99", "1,769.99");
		send(admin, post("/api/shifts/" + adminShift.read("$.id") + "/movements"), Map.of("requestKey",
				UUID.randomUUID(), "type", "IN", "amount", "0.01", "reason", "Coin"))
			.expect(200);
		voidOrder(admin, cash, voiding("Test", null)).expect(200);
		// A card refund needs no cash.
		voidOrder(admin, card, voiding("Test", null)).expect(200);

		Reply counted = send(admin, post("/api/shifts/" + adminShift.read("$.id") + "/close"),
				Map.of("countedCash", "0"))
			.expect(200);
		assertThat(counted.<String>read("$.result.cashRefunds")).isEqualTo("1770.00");
		assertThat(counted.<String>read("$.result.cardRefunds")).isEqualTo("1770.00");
		assertThat(counted.<String>read("$.result.expectedCash")).isEqualTo("0.00");
		Reply other = send(post("/api/shifts/" + cashierShift.read("$.id") + "/close"), Map.of("countedCash", "1870"))
			.expect(200);
		assertThat(other.<String>read("$.result.difference")).isEqualTo("0.00");
	}

	@Test
	void refundsOnce() throws Exception {
		openShift(cashier, "0");
		Reply order = paidOrder("CASH");
		Map<String, Object> request = voiding("Test", PASSWORD);

		voidOrder(cashier, order, request).expect(200);
		voidOrder(cashier, order, request).expect(200);
		voidOrder(cashier, order, voiding("Again", PASSWORD)).expect(409, "INVALID_ORDER_STATUS");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_void WHERE order_id = ?", Integer.class,
				order.<Integer>read("$.id")))
			.isEqualTo(1);
	}

	@Test
	void onlyPaidOrdersCanBeVoided() throws Exception {
		openShift(admin, "0");
		voidOrder(admin, specOrder(), voiding("Test", null)).expect(409, "INVALID_ORDER_STATUS");
	}

	@Test
	void aVoidedOrderNoLongerCountsForTheCustomer() throws Exception {
		openShift(cashier, "0");
		Reply customer = send(post("/api/customers"),
				Map.of("name", "Kamala", "phone", "+4479" + System.nanoTime() % 100_000_000))
			.expect(201);
		Reply order = paidOrder("CASH");
		jdbc.update("UPDATE orders SET customer_id = ? WHERE id = ?", customer.<Integer>read("$.id"),
				order.<Integer>read("$.id"));
		String history = "/api/customers/" + customer.read("$.id") + "/orders";
		assertThat(read(history).<String>read("$.totalSpent")).isEqualTo("1770.00");

		voidOrder(cashier, order, voiding("Test", PASSWORD)).expect(200);
		assertThat(read(history).<String>read("$.totalSpent")).isEqualTo("0.00");
		assertThat(read(history).<List<String>>read("$.orders.content[*].status")).containsExactly("VOIDED");
	}

}
