package com.sukiri.pos.service.printing;

import com.sukiri.pos.config.PrintingProperties;
import com.sukiri.pos.dto.response.DayEndResponse;
import com.sukiri.pos.dto.response.RevenueReportResponse;
import com.sukiri.pos.dto.response.ShiftSummaryResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/** The Z report for one business day (REP-16, REP-17) */
@Component
public class DayEndLayout {

	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

	private final int width;

	private final Clock clock;

	DayEndLayout(PrintingProperties properties, Clock clock) {
		this.width = properties.width();
		this.clock = clock;
	}

	public String render(String businessName, DayEndResponse dayEnd, Instant printedAt) {
		RevenueReportResponse report = dayEnd.report();
		RevenueReportResponse.Sales sales = report.sales();
		RevenueReportResponse.Collected collected = report.collected();
		TicketText text = new TicketText(width).rule('=').centredWrapped(businessName).centred("DAY-END (Z) REPORT");
		if (report.toDate()) {
			text.centred("*** TO DATE ***");
		}
		text.rule('=')
			.sides("Business day", DATE.format(report.from()))
			.sides("Printed", TIME.format(printedAt.atZone(clock.getZone())));
		if (dayEnd.openShifts() > 0) {
			text.rule('-')
				.wrapped("WARNING: ", dayEnd.openShifts() + (dayEnd.openShifts() == 1 ? " shift is" : " shifts are")
						+ " still open. These figures may not be final.");
		}
		text.rule('-')
			.sides("Paid orders", String.valueOf(sales.orders()))
			.sides("Gross sales", MoneyText.format(sales.grossSales()))
			.sides("Discounts", MoneyText.format(sales.discounts().negate()))
			.sides("REVENUE", MoneyText.format(sales.revenue()))
			.rule('-')
			.wrapped("", "Not included in revenue")
			.sides("Service charge", MoneyText.format(collected.serviceCharge()))
			.sides("VAT", MoneyText.format(collected.vat()))
			.rule('-')
			.sides("Cash", MoneyText.format(collected.cash()))
			.sides("Card", MoneyText.format(collected.card()))
			.sides("TOTAL COLLECTED", MoneyText.format(collected.total()))
			.rule('-')
			.sides("Voided orders", String.valueOf(report.losses().voidedOrders()))
			.sides("Value of voided orders", MoneyText.format(report.losses().voidedValue()))
			.rule('-')
			.wrapped("", dayEnd.shifts().isEmpty() ? "No shifts" : "Shifts");
		for (ShiftSummaryResponse shift : dayEnd.shifts()) {
			text.sides("%04d ".formatted(shift.id()) + shift.userName(), result(shift));
		}
		return text.rule('=').toString();
	}

	private static String result(ShiftSummaryResponse shift) {
		return switch (shift.status()) {
			case OPEN -> "STILL OPEN";
			case COUNTED -> "NOT CLOSED, " + MoneyText.difference(shift.difference());
			case CLOSED -> MoneyText.difference(shift.difference());
		};
	}

}
