package com.sukiri.pos.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.sukiri.pos.SetClock;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

/** Starts at midday on Wednesday 5 March 2031, a day no other test uses. Each test is rolled back. */
@Import(SetClock.Configuration.class)
class ReportApiTests extends OrderApiTestBase {

	private static final String TODAY = "2031-03-05";

	@Autowired
	private SetClock setClock;

	private Reply shift;

	/** The food costs in spec section 9.4: Rs. 450.00 for a kottu and Rs. 600.00 for a rice */
	@BeforeEach
	void openTheShop() throws Exception {
		setClock.set(TODAY + "T06:30:00Z");
		jdbc.update("UPDATE ingredient SET quantity = 100000, avg_unit_cost = 10 WHERE id = ?", ingredient.getId());
		jdbc.update("UPDATE recipe_line SET quantity = 45 WHERE item_id = ?", kottu.getId());
		jdbc.update("UPDATE recipe_line SET quantity = 60 WHERE item_id = ?", rice.getId());
		openShift();
	}

	private void openShift() throws Exception {
		shift = send(post("/api/shifts"), Map.of("openingFloat", "0")).expect(201);
	}

	/** Closes the empty drawer and opens it again at another time. */
	private void moveTo(String instant) throws Exception {
		send(post("/api/shifts/" + shift.read("$.id") + "/close"), Map.of("countedCash", "0")).expect(200);
		setClock.set(instant);
		openShift();
	}

	private Reply cook(Reply order) throws Exception {
		return send(post(order.path() + "/kots"), Map.of("requestKey", UUID.randomUUID())).expect(200);
	}

	private Reply pay(Reply order, String method) throws Exception {
		String total = read(order.path()).read("$.total");
		Map<String, Object> payment = new HashMap<>(
				Map.of("requestKey", UUID.randomUUID(), "method", method, "expectedTotal", total));
		if (method.equals("CASH")) {
			payment.put("cashReceived", total);
		}
		return send(post(order.path() + "/payment"), payment).expect(200);
	}

	/** The order in spec section 9.4, with its discount */
	private Reply paidSpecOrder(String method) throws Exception {
		Reply order = cook(specOrder());
		send(put(order.path() + "/discount"), discount("PERCENT", "10", null, null)).expect(200);
		return pay(order, method);
	}

	/** One rice to take away: Rs. 1,500.00 revenue and Rs. 270.00 VAT */
	private Reply paidRice(String method) throws Exception {
		return pay(cook(create("TAKEAWAY", line(rice, 1)).expect(201)), method);
	}

	private Map<String, Object> approved() {
		return Map.of("requestKey", UUID.randomUUID(), "reason", "Test", "approval",
				Map.of("username", admin.getUsername(), "password", PASSWORD));
	}

	private Reply report(String period, String date) throws Exception {
		return send(admin, get("/api/reports/revenue").param("period", period).param("date", date), null).expect(200);
	}

	private static void assertFigures(Reply report, Map<String, Object> figures) {
		figures.forEach((path, expected) -> assertThat(report.<Object>read("$." + path)).as(path).isEqualTo(expected));
	}

	/** Acceptance scenario 2 */
	@Test
	void showsTheFiguresInTheSpec() throws Exception {
		paidSpecOrder("CASH");
		Reply report = report("DAY", TODAY);

		assertFigures(report,
				Map.of("sales.orders", 1, "sales.grossSales", "3900.00", "sales.discounts", "390.00", "sales.revenue",
						"3510.00", "sales.averageRevenue", "3510.00", "sales.foodCost", "1500.00", "sales.grossProfit",
						"2010.00", "sales.marginPercent", "57.26", "toDate", true));
		assertFigures(report, Map.of("collected.serviceCharge", "351.00", "collected.vat", "694.98", "collected.cash",
				"4555.98", "collected.card", "0.00", "collected.total", "4555.98"));
		assertThat(report.<Object>read("$.sscl")).isNull();
		// Paid at 12:00 in Sri Lanka
		assertThat(report.<List<Integer>>read("$.breakdown[*].hour")).containsExactly(12);
		assertThat(report.<List<String>>read("$.items[*].name")).containsExactly(kottu.getName(), rice.getName());
		assertThat(report.<List<Integer>>read("$.items[*].quantity")).containsExactly(2, 1);
		assertThat(report.<List<String>>read("$.items[*].revenue")).containsExactly("2160.00", "1350.00");
		assertThat(report.<List<String>>read("$.items[*].grossProfit")).containsExactly("1260.00", "750.00");
	}

	/** Acceptance scenario 26 */
	@Test
	void estimatesSsclWithoutChangingTheProfit() throws Exception {
		setting("sscl_registered", true);
		paidSpecOrder("CARD");
		assertFigures(report("DAY", TODAY), Map.of("sscl.turnover", "3861.00", "sscl.estimate", "96.53",
				"sales.grossProfit", "2010.00", "collected.card", "4555.98"));

		setting("sscl_liable_share", "50");
		assertFigures(report("DAY", TODAY), Map.of("sscl.estimate", "48.26"));
	}

	/** The second table in spec section 9.5 */
	@Test
	void takesIncludedChargesOutOfTheSales() throws Exception {
		setting("prices_include_service_charge", true);
		setting("prices_include_vat", true);
		paidSpecOrder("CASH");
		// 3,900.00 / (1.10 x 1.18) = 3,004.62
		assertFigures(report("DAY", TODAY), Map.of("sales.grossSales", "3004.62", "sales.discounts", "300.46",
				"sales.revenue", "2704.16", "collected.total", "3510.00"));
	}

	/** Acceptance scenario 16 */
	@Test
	void aLaterCostChangesNothing() throws Exception {
		paidSpecOrder("CASH");
		String before = report("DAY", TODAY).body();
		jdbc.update("UPDATE ingredient SET avg_unit_cost = 99 WHERE id = ?", ingredient.getId());
		assertThat(report("DAY", TODAY).body()).isEqualTo(before);
	}

	/** REP-07 and REP-09 */
	@Test
	void lossesStayApartFromTheProfit() throws Exception {
		paidSpecOrder("CASH");
		Reply voided = paidRice("CASH");
		send(post(voided.path() + "/void"), approved()).expect(200);
		Reply changed = cook(specOrder());
		send(post(changed.linePath(1) + "/cancel"), approved()).expect(200);
		send(post(cook(specOrder()).path() + "/cancel"), approved()).expect(200);
		// Never sent to the kitchen, so nothing was lost
		send(post(specOrder().path() + "/cancel"), Map.of()).expect(200);

		Reply report = report("DAY", TODAY);
		assertFigures(report, Map.of("sales.orders", 1, "sales.revenue", "3510.00", "sales.grossProfit", "2010.00",
				"collected.cash", "4555.98"));
		assertFigures(report,
				Map.of("losses.voidedOrders", 1, "losses.voidedValue", "1770.00", "losses.voidedFoodCost", "600.00",
						"losses.cancelledLines", 3, "losses.cancelledFoodCost", "2100.00", "losses.totalFoodCost",
						"2700.00"));
	}

	/** REP-08, REP-10 and REP-11 */
	@Test
	void weeksAndMonthsAreTheSumOfTheirDays() throws Exception {
		moveTo("2031-02-28T06:30:00Z");
		paidRice("CARD");
		moveTo("2031-03-01T06:30:00Z");
		paidRice("CARD");
		// One second into Monday, and one second before the end of Sunday, in Sri Lanka
		moveTo("2031-03-02T18:30:00Z");
		paidSpecOrder("CARD");
		moveTo("2031-03-09T18:29:59Z");
		paidRice("CARD");
		moveTo("2031-03-10T06:30:00Z");
		paidRice("CARD");

		Reply week = report("WEEK", TODAY);
		assertFigures(week, Map.of("from", "2031-03-03", "to", "2031-03-09", "toDate", false, "sales.orders", 2,
				"sales.revenue", "5010.00", "sales.averageRevenue", "2505.00", "sales.marginPercent", "58.08"));
		assertThat(week.<List<Integer>>read("$.breakdown[*].orders")).containsExactly(1, 0, 0, 0, 0, 0, 1);
		assertThat(week.<List<String>>read("$.breakdown[*].revenue")).startsWith("3510.00", "0.00")
			.endsWith("0.00", "1500.00");
		assertThat(week.<Object>read("$.breakdown[1].marginPercent")).isNull();

		Reply month = report("MONTH", TODAY);
		assertFigures(month, Map.of("from", "2031-03-01", "to", "2031-03-31", "toDate", true, "sales.orders", 4,
				"sales.revenue", "8010.00"));
		// Days that have not come yet are left out.
		assertThat(month.<List<String>>read("$.breakdown[*].date")).hasSize(10).endsWith("2031-03-10");
		assertFigures(report("DAY", "2031-03-09"), Map.of("breakdown[0].hour", 23, "toDate", false));
	}

	@Test
	void aDayWithoutSalesHasNoMargin() throws Exception {
		Reply report = report("DAY", TODAY);
		assertFigures(report, Map.of("sales.orders", 0, "sales.revenue", "0.00", "collected.total", "0.00",
				"losses.totalFoodCost", "0.00", "vat.difference", "0.00", "breakdown", List.of(), "items", List.of()));
		assertThat(report.<Object>read("$.sales.marginPercent")).isNull();
		assertThat(report.<Object>read("$.sales.averageRevenue")).isNull();
	}

	/** Acceptance scenario 20 */
	@Test
	void reclaimableVatIsNotAStockCost() throws Exception {
		String value = "SELECT quantity * avg_unit_cost FROM ingredient WHERE id = ?";
		BigDecimal before = jdbc.queryForObject(value, BigDecimal.class, ingredient.getId());
		send(admin, post("/api/ingredients/" + ingredient.getId() + "/deliveries"), Map.of("requestKey", UUID.randomUUID(),
				"quantity", "1000", "costBeforeVat", "10000", "vatPaid", "1800"))
			.expect(201);

		assertThat(jdbc.queryForObject(value, BigDecimal.class, ingredient.getId()).subtract(before))
			.isEqualByComparingTo("10000");
		assertFigures(report("DAY", TODAY), Map.of("vat.reclaimable", "1800.00"));
	}

	/** REP-13 */
	@Test
	void comparesVatCollectedAndReclaimable() throws Exception {
		paidRice("CASH");
		for (boolean reclaimable : new boolean[] { true, false }) {
			send(admin, post("/api/ingredients/" + ingredient.getId() + "/deliveries"),
					Map.of("requestKey", UUID.randomUUID(), "quantity", "10", "costBeforeVat", "2000", "vatPaid", "360",
							"vatReclaimable", reclaimable))
				.expect(201);
		}
		assertFigures(report("DAY", TODAY),
				Map.of("vat.collected", "270.00", "vat.reclaimable", "360.00", "vat.difference", "-90.00"));
	}

	/** REP-12 */
	@Test
	void exportsToASpreadsheet() throws Exception {
		jdbc.update("UPDATE item SET name = ? WHERE id = ?", "=1+1, \"hot\"" + unique, rice.getId());
		jdbc.update("UPDATE recipe_line SET quantity = 200 WHERE item_id = ?", rice.getId());
		paidRice("CASH");
		String csv = send(admin, get("/api/reports/revenue.csv").param("period", "DAY").param("date", TODAY), null)
			.expect(200)
			.body();
		assertThat(csv.lines()).contains("Revenue report,day", "From," + TODAY, "Status,To date", "Revenue,1500.00",
				"Gross profit,-500.00", TODAY + ",12:00,1,1500.00,2000.00,-500.00,-33.33",
				"\"'=1+1, \"\"hot\"\"" + unique + "\",1,1500.00,2000.00,-500.00,-33.33");
	}

	/** REP-16 and REP-17 */
	@Test
	void theDayEndsWithItsShifts() throws Exception {
		paidSpecOrder("CASH");
		paidRice("CARD");
		send(post(paidRice("CARD").path() + "/void"), approved()).expect(200);
		String path = "/api/reports/day-end";
		Reply open = send(admin, get(path).param("date", TODAY), null).expect(200);
		assertFigures(open, Map.of("openShifts", 1, "shifts[0].status", "OPEN", "report.sales.revenue", "5010.00"));
		assertThat(open.<Object>read("$.shifts[0].difference")).isNull();
		assertThat(send(admin, post(path + "/print").param("date", TODAY), null).expect(200).<String>read("$.content"))
			.contains("*** TO DATE ***", "WARNING: 1 shift is still open.", "STILL OPEN");

		String close = "/api/shifts/" + shift.read("$.id") + "/close";
		send(post(close), Map.of("countedCash", "4500")).expect(200);
		send(post(close), Map.of("reason", "Wrong change")).expect(200);
		setClock.set("2031-03-06T06:30:00Z");
		Reply print = send(admin, post(path + "/print").param("date", TODAY), null).expect(200);
		String text = print.read("$.content");
		assertThat(text.lines().map(line -> line.strip().replaceAll(" {2,}", " "))).containsSubsequence(
				"DAY-END (Z) REPORT", "Business day 05/03/2031", "Paid orders 2", "Gross sales Rs. 5,400.00",
				"Discounts -Rs. 390.00", "REVENUE Rs. 5,010.00", "Service charge Rs. 351.00", "VAT Rs. 964.98",
				"Cash Rs. 4,555.98", "Card Rs. 1,770.00", "TOTAL COLLECTED Rs. 6,325.98", "Voided orders 1",
				"Value of voided orders Rs. 1,770.00");
		assertThat(text).contains("Test Cashier", "Rs. 55.98 short").doesNotContain("WARNING", "TO DATE");
		assertThat(text.lines()).allSatisfy(line -> assertThat(line).hasSizeLessThanOrEqualTo(48));

		// Cashiers must not find the same figures through the print job.
		String job = "/api/print-jobs/" + print.read("$.id");
		read(job).expect(404);
		send(admin, get(job), null).expect(200);
	}

	@Test
	void aShiftReportIsNotForOtherCashiers() throws Exception {
		send(admin, post("/api/shifts"), Map.of("openingFloat", "0")).expect(201);
		Integer adminShift = send(admin, get("/api/shifts/current"), null).read("$.id");
		Reply closed = send(admin, post("/api/shifts/" + adminShift + "/close"), Map.of("countedCash", "0"));
		read("/api/print-jobs/" + closed.read("$.lastPrint.id")).expect(404);

		Reply own = send(post("/api/shifts/" + shift.read("$.id") + "/close"), Map.of("countedCash", "0"));
		read("/api/print-jobs/" + own.read("$.lastPrint.id")).expect(200);
	}

	@ParameterizedTest
	@ValueSource(strings = { "revenue?period=DAY&date=" + TODAY, "revenue.csv?period=DAY&date=" + TODAY,
			"day-end?date=" + TODAY })
	void revenueIsForAdmins(String report) throws Exception {
		read("/api/reports/" + report).expect(403, "FORBIDDEN");
	}

	@ParameterizedTest
	@ValueSource(strings = { "revenue?period=DAY&date=2031-03-06", "revenue?period=YEAR&date=" + TODAY,
			"revenue?period=DAY", "day-end?date=2031-03-06", "day-end?date=today", "day-end",
			"day-end?date=-9999-01-01", "revenue?period=MONTH&date=-999999999-01-01" })
	void refusesOtherPeriods(String report) throws Exception {
		send(admin, get("/api/reports/" + report), null).expect(400);
	}

}
