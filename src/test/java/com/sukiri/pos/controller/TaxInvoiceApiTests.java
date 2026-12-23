package com.sukiri.pos.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.sukiri.pos.SetClock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

/** It is midday on 23 December 2026. Each test is rolled back, so nothing is printed. */
@Import(SetClock.Configuration.class)
class TaxInvoiceApiTests extends OrderApiTestBase {

	private static final String TODAY = "2026-12-23T06:30:00Z";

	@Autowired
	private SetClock setClock;

	@BeforeEach
	void registerTheBusiness() throws Exception {
		setClock.set(TODAY);
		jdbc.update("UPDATE ingredient SET quantity = 1000, avg_unit_cost = 1 WHERE id = ?", ingredient.getId());
		jdbc.update("UPDATE settings SET tin = '123456789', address = ?, phone = '081 234 5678'",
				"12 Main Street,\nKandy");
		send(post("/api/shifts"), Map.of("openingFloat", "5000")).expect(201);
	}

	/** The order in spec section 9.4, with its discount: Rs. 4,555.98 */
	private Reply paidOrder() throws Exception {
		Reply order = specOrder();
		send(post(order.path() + "/kots"), Map.of("requestKey", UUID.randomUUID())).expect(200);
		Reply total = send(put(order.path() + "/discount"), discount("PERCENT", "10", null, null)).expect(200);
		return send(post(order.path() + "/payment"), Map.of("requestKey", UUID.randomUUID(), "method", "CASH",
				"expectedTotal", total.read("$.total"), "cashReceived", "5000"))
			.expect(200);
	}

	private static Map<String, Object> buyer(String tin) {
		Map<String, Object> buyer = new HashMap<>(
				Map.of("buyerName", " Lanka Traders (Pvt) Ltd ", "buyerAddress", "45 Galle Road\r\nColombo 03"));
		buyer.put("buyerTin", tin);
		return buyer;
	}

	private Reply issue(Reply order, Map<String, Object> buyer) throws Exception {
		return send(post(order.path() + "/tax-invoice"), buyer);
	}

	@Test
	void followsTheGazette() throws Exception {
		Reply order = paidOrder();
		assertThat(read(order.path() + "/tax-invoice").status()).isEqualTo(204);
		Reply invoice = issue(order, buyer("987654321")).expect(200);

		assertThat(invoice.<String>read("$.number")).matches("26DEC_SH01_[1-9]\\d*").hasSizeLessThanOrEqualTo(40);
		assertThat(invoice.<String>read("$.valueOfSupply")).isEqualTo("3861.00");
		assertThat(invoice.<String>read("$.vat")).isEqualTo("694.98");
		assertThat(invoice.<String>read("$.total")).isEqualTo("4555.98");
		String text = invoice.read("$.lastPrint.content");
		assertThat(text.lines().map(String::strip).map(line -> line.replaceAll(" {2,}", " "))).containsSubsequence(
				"TAX INVOICE", "SUPPLIER", "TIN: 123456789", "Name: Sukiri Hotel", "Address: 12 Main Street, Kandy",
				"Tel: 081 234 5678", "PURCHASER", "TIN: 987654321", "Name: Lanka Traders (Pvt) Ltd",
				"Address: 45 Galle Road, Colombo 03", "Tax Invoice No. " + invoice.read("$.number"),
				"Date of Invoice 12/23/2026", "Date of Supply 12/23/2026", "2 x Rs. 1,080.00 Rs. 2,160.00",
				"1 x Rs. 1,350.00 Rs. 1,350.00", "Service charge Rs. 351.00", "Total value of supply Rs. 3,861.00",
				"VAT 18% Rs. 694.98", "TOTAL INCLUDING VAT Rs. 4,555.98", "Mode of payment Cash");
		assertThat(text).doesNotContain("***");
		assertThat(text.lines()).allSatisfy(line -> assertThat(line).hasSizeLessThanOrEqualTo(48));
	}

	/** Acceptance scenario 23 */
	@Test
	void eachSaleHasOneInvoice() throws Exception {
		Reply order = paidOrder();
		Reply first = issue(order, buyer("987654321")).expect(200);
		Reply again = issue(order, buyer("111111111")).expect(200);
		assertThat(again.<String>read("$.number")).isEqualTo(first.<String>read("$.number"));
		assertThat(again.<String>read("$.buyerTin")).isEqualTo("987654321");

		Reply copy = send(post(order.path() + "/tax-invoice/print"), null).expect(200);
		assertThat(copy.<String>read("$.number")).isEqualTo(first.<String>read("$.number"));
		assertThat(copy.<String>read("$.lastPrint.content")).contains("*** COPY ONLY ***");
	}

	@Test
	void numbersContinueIntoTheNextMonth() throws Exception {
		Reply december = issue(paidOrder(), buyer("987654321")).expect(200);
		int number = Integer.parseInt(december.<String>read("$.number").split("_")[2]);
		Reply order = paidOrder();
		setClock.set("2027-01-02T06:30:00Z");

		Reply january = issue(order, buyer("987654321")).expect(200);
		assertThat(january.<String>read("$.number")).isEqualTo("27JAN_SH01_" + (number + 1));
		assertThat(january.<String>read("$.lastPrint.content")).containsPattern("Date of Invoice +01/02/2027")
			.containsPattern("Date of Supply +12/23/2026");
	}

	/** Acceptance scenario 24 */
	@Test
	void endsAfter28Days() throws Exception {
		Reply inTime = paidOrder();
		Reply tooLate = paidOrder();
		setClock.set("2027-01-20T18:29:59Z");
		issue(inTime, buyer("987654321")).expect(200);
		setClock.set("2027-01-20T18:30:00Z");
		assertThat(issue(tooLate, buyer("987654321")).expect(409, "TAX_INVOICE_NOT_ALLOWED").<String>read("$.detail"))
			.contains("within 28 days");
	}

	@Test
	void onlyAGovernmentBodyMayHaveNoTin() throws Exception {
		Reply order = paidOrder();
		Reply refused = issue(order, buyer(null)).expect(400, "VALIDATION_FAILED");
		assertThat(refused.<String>read("$.errors[0].field")).isEqualTo("buyerTin");

		Map<String, Object> council = buyer(" ");
		council.put("governmentBody", true);
		assertThat(issue(order, council).expect(200).<String>read("$.lastPrint.content"))
			.contains("None (government body)");
	}

	@ParameterizedTest
	@CsvSource({ "buyerTin, 12345678", "buyerName, ' '", "buyerName, නිමල්", "buyerAddress, ' '" })
	void checksTheDetailsOfTheBuyer(String field, String value) throws Exception {
		Map<String, Object> buyer = buyer("987654321");
		buyer.put(field, value);
		assertThat(issue(paidOrder(), buyer).expect(400, "VALIDATION_FAILED").<List<String>>read("$.errors[*].field"))
			.containsOnly(field);
	}

	@ParameterizedTest
	@ValueSource(strings = { "vat_registered = 0", "tin = NULL", "address = NULL" })
	void needsARegisteredBusinessWithItsDetails(String setting) throws Exception {
		Reply order = paidOrder();
		jdbc.update("UPDATE settings SET " + setting);
		issue(order, buyer("987654321")).expect(409, "TAX_INVOICE_NOT_ALLOWED");
	}

	@Test
	void needsAPaidOrderWithVat() throws Exception {
		issue(specOrder(), buyer("987654321")).expect(409, "TAX_INVOICE_NOT_ALLOWED");

		jdbc.update("UPDATE settings SET vat_registered = 0");
		Reply withoutVat = paidOrder();
		jdbc.update("UPDATE settings SET vat_registered = 1");
		assertThat(issue(withoutVat, buyer("987654321")).expect(409).<String>read("$.detail")).contains("No VAT");
	}

	/** TAX-11 */
	@Test
	void laterChangesNeverAlterIt() throws Exception {
		Reply order = paidOrder();
		issue(order, buyer("987654321")).expect(200);
		jdbc.update("UPDATE settings SET business_name = 'New Name', tin = '999999999'");

		assertThat(send(post(order.path() + "/tax-invoice/print"), null).<String>read("$.lastPrint.content"))
			.contains("Sukiri Hotel", "123456789")
			.doesNotContain("New Name", "999999999");
		assertThatThrownBy(() -> jdbc.update("UPDATE tax_invoice SET total = 1 WHERE order_id = ?",
				order.<Integer>read("$.id")))
			.rootCause()
			.hasMessageContaining("denied");
	}

	/** TAX-10 */
	@Test
	void aVoidCancelsIt() throws Exception {
		Reply order = paidOrder();
		Reply invoice = issue(order, buyer("987654321")).expect(200);
		send(admin, post("/api/shifts"), Map.of("openingFloat", "10000")).expect(201);
		send(admin, post(order.path() + "/void"), Map.of("requestKey", UUID.randomUUID(), "reason", "Test")).expect(200);

		Reply cancelled = read(order.path() + "/tax-invoice").expect(200);
		assertThat(cancelled.<String>read("$.number")).isEqualTo(invoice.<String>read("$.number"));
		assertThat(cancelled.<String>read("$.cancelledAt")).isNotNull();
		assertThat(send(post(order.path() + "/tax-invoice/print"), null).<String>read("$.lastPrint.content"))
			.contains("*** CANCELLED ***");

		Reply voided = paidOrder();
		send(admin, post(voided.path() + "/void"), Map.of("requestKey", UUID.randomUUID(), "reason", "Test")).expect(200);
		issue(voided, buyer("987654321")).expect(409, "TAX_INVOICE_NOT_ALLOWED");
	}

}
