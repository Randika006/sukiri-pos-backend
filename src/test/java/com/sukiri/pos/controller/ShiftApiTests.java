package com.sukiri.pos.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.sukiri.pos.TestUsers;
import com.sukiri.pos.entity.Role;
import com.sukiri.pos.entity.User;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataIntegrityViolationException;

/** Each test is rolled back, so nothing is printed. */
class ShiftApiTests extends OrderApiTestBase {

	private static final String SHIFTS = "/api/shifts";

	private Reply open(User user, String openingFloat) throws Exception {
		return send(user, post(SHIFTS), Map.of("openingFloat", openingFloat));
	}

	private static String pathOf(Reply shift) {
		return SHIFTS + "/" + shift.read("$.id");
	}

	private Reply move(Reply shift, String type, String amount, String reason) throws Exception {
		return send(post(pathOf(shift) + "/movements"),
				Map.of("requestKey", UUID.randomUUID(), "type", type, "amount", amount, "reason", reason));
	}

	private Reply close(User user, Reply shift, String counted, String reason) throws Exception {
		Map<String, Object> body = new HashMap<>();
		body.put("countedCash", counted);
		body.put("reason", reason);
		return send(user, post(pathOf(shift) + "/close"), body);
	}

	@Test
	void opensOneShiftForEachUser() throws Exception {
		assertThat(read(SHIFTS + "/current").status()).isEqualTo(204);
		Reply shift = open(cashier, "5000").expect(201);

		assertThat(shift.<String>read("$.status")).isEqualTo("OPEN");
		assertThat(shift.<String>read("$.openingFloat")).isEqualTo("5000.00");
		assertThat(shift.<String>read("$.userName")).isEqualTo("Test Cashier");
		assertThat(read(SHIFTS + "/current").expect(200).body()).isEqualTo(shift.body());
		open(cashier, "0").expect(409, "SHIFT_ALREADY_OPEN");
		open(admin, "0").expect(201);
		assertThatThrownBy(() -> jdbc.update("""
				INSERT INTO cash_shift (user_id, opening_float, opened_at, business_date, created_at, updated_at, version)
				VALUES (?, 0, NOW(), NOW(), NOW(), NOW(), 0)""", cashier.getId()))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("uk_cash_shift_open_user");
	}

	/** SHF-04 to SHF-06 */
	@Test
	void countsBeforeShowingWhatWasExpected() throws Exception {
		Reply shift = open(cashier, "5000").expect(201);
		move(shift, "IN", "1000", "Change from the bank").expect(200);
		Reply moved = move(shift, "OUT", "500", " Bought gas ").expect(200);
		assertThat(moved.<List<String>>read("$.movements[*].reason")).containsExactly("Change from the bank",
				"Bought gas");
		assertThat(moved.<Object>read("$.result")).isNull();
		assertThat(moved.body()).doesNotContain("expected", "5500");

		close(cashier, shift, null, "Reason first").expect(400, "VALIDATION_FAILED");
		Reply counted = close(cashier, shift, "5444.02", null).expect(200);
		assertThat(counted.<String>read("$.status")).isEqualTo("COUNTED");
		assertThat(counted.<String>read("$.result.expectedCash")).isEqualTo("5500.00");
		assertThat(counted.<String>read("$.result.difference")).isEqualTo("-55.98");
		assertThat(counted.<Object>read("$.lastPrint")).isNull();

		// The count is fixed now that the expected amount is known.
		close(cashier, shift, "5500", null).expect(400, "VALIDATION_FAILED");
		assertThat(close(cashier, shift, "5444.02", null).expect(200).<String>read("$.status")).isEqualTo("COUNTED");
		assertThat(close(cashier, shift, null, " ").expect(400).<String>read("$.errors[0].field")).isEqualTo("reason");
		move(shift, "IN", "55.98", "Found it").expect(409, "SHIFT_NOT_OPEN");
		open(cashier, "0").expect(409, "SHIFT_ALREADY_OPEN");

		Reply closed = close(cashier, shift, null, "Wrong change given").expect(200);
		assertThat(closed.<String>read("$.status")).isEqualTo("CLOSED");
		assertThat(closed.<String>read("$.closedBy")).isEqualTo("Test Cashier");
		assertThat(closed.<String>read("$.lastPrint.content")).contains("SHIFT REPORT", "Cashier: Test Cashier",
				"Rs. 5,000.00", "Rs. 1,000.00", "-Rs. 500.00", "Rs. 5,500.00", "Rs. 5,444.02", "Rs. 55.98 short",
				"Reason: Wrong change given", "Bought gas")
			.doesNotContain("Closed by");
		assertThat(close(cashier, shift, "1", "Again").expect(200).body()).isEqualTo(closed.body());
		assertThat(read(SHIFTS + "/current").status()).isEqualTo(204);
		open(cashier, "0").expect(201);
	}

	@Test
	void anExactCountClosesAtOnce() throws Exception {
		Reply shift = open(cashier, "0").expect(201);
		Reply closed = close(cashier, shift, "0", null).expect(200);

		assertThat(closed.<String>read("$.status")).isEqualTo("CLOSED");
		assertThat(closed.<String>read("$.lastPrint.content")).contains("Exact");
	}

	/** SHF-03 */
	@Test
	void cannotTakeOutMoreThanThereIs() throws Exception {
		Reply shift = open(cashier, "1000").expect(201);

		Reply refused = move(shift, "OUT", "1000.01", "Gas").expect(400, "VALIDATION_FAILED");
		assertThat(refused.<String>read("$.errors[0].field")).isEqualTo("amount");
		assertThat(refused.body()).doesNotContain("1000.00", "1,000.00");
		move(shift, "OUT", "1000", "Gas").expect(200);
		move(shift, "OUT", "0.01", "Gas").expect(400, "VALIDATION_FAILED");
	}

	@Test
	void aRepeatedMovementIsCountedOnce() throws Exception {
		Reply shift = open(cashier, "1000").expect(201);
		Map<String, Object> movement = Map.of("requestKey", UUID.randomUUID(), "type", "OUT", "amount", "600", "reason",
				"Gas");

		send(post(pathOf(shift) + "/movements"), movement).expect(200);
		Reply repeated = send(post(pathOf(shift) + "/movements"), movement).expect(200);
		assertThat(repeated.<List<?>>read("$.movements")).hasSize(1);
	}

	@Test
	void onlyAnAdminCanUseTheShiftOfSomeoneElse() throws Exception {
		User other = TestUsers.create("Other Cashier", Role.CASHIER);
		entityManager.persist(other);
		entityManager.flush();
		Reply shift = open(other, "100").expect(201);

		read(pathOf(shift)).expect(403, "FORBIDDEN");
		move(shift, "IN", "1", "Test").expect(403, "FORBIDDEN");
		close(cashier, shift, "100", null).expect(403, "FORBIDDEN");
		read(SHIFTS).expect(403, "FORBIDDEN");
		send(post(pathOf(shift) + "/report/print"), null).expect(403, "FORBIDDEN");

		Reply closed = close(admin, shift, "100", null).expect(200);
		assertThat(closed.<String>read("$.closedBy")).isEqualTo("Test Admin");
		assertThat(closed.<String>read("$.lastPrint.content")).contains("Closed by");
		Reply all = send(admin, get(SHIFTS), null)
			.expect(200);
		assertThat(all.<List<Integer>>read("$.content[*].id")).contains(shift.<Integer>read("$.id"));
	}

	/** SHF-08 */
	@Test
	void marksAShiftFromAnEarlierDay() throws Exception {
		Reply shift = open(cashier, "0").expect(201);
		assertThat(shift.<Boolean>read("$.overdue")).isFalse();
		jdbc.update("UPDATE cash_shift SET business_date = business_date - INTERVAL 1 DAY WHERE id = ?",
				shift.<Integer>read("$.id"));

		assertThat(read(SHIFTS + "/current").<Boolean>read("$.overdue")).isTrue();
		assertThat(close(cashier, shift, "0", null).<Boolean>read("$.overdue")).isFalse();
	}

	@Test
	void reprintsTheReportOfAClosedShift() throws Exception {
		Reply shift = open(cashier, "0").expect(201);
		send(post(pathOf(shift) + "/report/print"), null).expect(409, "SHIFT_NOT_OPEN");
		close(cashier, shift, "0", null).expect(200);

		Reply reprint = send(post(pathOf(shift) + "/report/print"), null).expect(200);
		assertThat(reprint.<String>read("$.content")).contains("*** REPRINT ***");
	}

	@ParameterizedTest
	@CsvSource({ "-1", "1.234", "12345678901", "abc" })
	void refusesAmountsThatAreNotValid(String amount) throws Exception {
		open(cashier, amount).expect(400, "VALIDATION_FAILED");
		Reply shift = open(cashier, "10").expect(201);
		move(shift, "IN", amount, "Test").expect(400, "VALIDATION_FAILED");
		close(cashier, shift, amount, null).expect(400, "VALIDATION_FAILED");
	}

	/** Both reasons are on the shift report, and printers show other letters as "?" (SET-03). */
	@Test
	void reasonsCanBePrinted() throws Exception {
		Reply shift = open(cashier, "5000").expect(201);
		Reply moved = move(shift, "OUT", "100", "ගෑස්").expect(400, "VALIDATION_FAILED");
		assertThat(moved.<String>read("$.errors[0].field")).isEqualTo("reason");

		close(cashier, shift, "4000", null).expect(200);
		Reply closed = close(cashier, shift, null, "වැරදි මාරු").expect(400, "VALIDATION_FAILED");
		assertThat(closed.<String>read("$.errors[0].field")).isEqualTo("reason");
	}

	/** Larger ones would not fit the totals, and then the shift could never be closed. */
	@Test
	void refusesMoreCashThanAnyDrawerHolds() throws Exception {
		send(cashier, post("/api/shifts"), Map.of("openingFloat", "100000000")).expect(400, "VALIDATION_FAILED");
		Reply shift = open(cashier, "10").expect(201);
		move(shift, "IN", "9999999999.99", "Test").expect(400, "VALIDATION_FAILED");
		move(shift, "IN", "99999999.99", "Test").expect(200);
	}

	@Test
	void everyMovementNeedsAReason() throws Exception {
		Reply shift = open(cashier, "10").expect(201);
		move(shift, "IN", "5", " ").expect(400, "VALIDATION_FAILED");
		move(shift, "IN", "0", "Test").expect(400, "VALIDATION_FAILED");
	}

}
