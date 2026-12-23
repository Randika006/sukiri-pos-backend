package com.sukiri.pos.service.export;

import com.sukiri.pos.dto.response.RevenueReportResponse;
import com.sukiri.pos.dto.response.RevenueReportResponse.ItemSales;
import com.sukiri.pos.dto.response.RevenueReportResponse.Slice;
import java.math.BigDecimal;
import java.util.Locale;

/** A revenue report for a spreadsheet. Amounts are plain numbers, so that it can add them up (REP-12). */
public final class RevenueCsv {

	private static final String NOT_AVAILABLE = "N/A";

	private final StringBuilder text = new StringBuilder();

	private RevenueCsv() {
	}

	public static String of(RevenueReportResponse report) {
		return new RevenueCsv().write(report);
	}

	private String write(RevenueReportResponse report) {
		RevenueReportResponse.Sales sales = report.sales();
		row("Revenue report", report.period().name().toLowerCase(Locale.ROOT));
		row("From", report.from());
		row("To", report.to());
		row("Status", report.toDate() ? "To date" : "Complete");

		section("Sales", "Amount (Rs.)");
		row("Gross sales", sales.grossSales());
		row("Discounts", sales.discounts());
		row("Revenue", sales.revenue());
		row("Food cost", sales.foodCost());
		row("Gross profit", sales.grossProfit());
		row("Profit margin (%)", sales.marginPercent());
		row("Paid orders", sales.orders());
		row("Average revenue per order", sales.averageRevenue());

		section("Not included in revenue", "Amount (Rs.)");
		row("Service charge", report.collected().serviceCharge());
		row("VAT", report.collected().vat());

		section("Collected", "Amount (Rs.)");
		row("Cash", report.collected().cash());
		row("Card", report.collected().card());
		row("Total", report.collected().total());

		section("Date", "Hour", "Orders", "Revenue (Rs.)", "Food cost (Rs.)", "Gross profit (Rs.)", "Margin (%)");
		for (Slice slice : report.breakdown()) {
			row(slice.date(), slice.hour() == null ? "" : "%02d:00".formatted(slice.hour()), slice.orders(),
					slice.revenue(), slice.foodCost(), slice.grossProfit(), slice.marginPercent());
		}

		section("Item", "Quantity", "Revenue (Rs.)", "Food cost (Rs.)", "Gross profit (Rs.)", "Margin (%)");
		for (ItemSales item : report.items()) {
			row(item.name(), item.quantity(), item.revenue(), item.foodCost(), item.grossProfit(), item.marginPercent());
		}

		section("Losses, not taken off the profit", "Number", "Value (Rs.)", "Food cost (Rs.)");
		row("Voided orders", report.losses().voidedOrders(), report.losses().voidedValue(),
				report.losses().voidedFoodCost());
		row("Cancelled lines", report.losses().cancelledLines(), "", report.losses().cancelledFoodCost());

		section("VAT guide, not a tax return", "Amount (Rs.)");
		row("Collected on sales", report.vat().collected());
		row("Reclaimable on deliveries", report.vat().reclaimable());
		row("Difference", report.vat().difference());

		if (report.sscl() != null) {
			section("SSCL guide, not a tax return", "Amount (Rs.)");
			row("Revenue and service charge", report.sscl().turnover());
			row("Share charged (%)", report.sscl().liableShare());
			row("Rate (%)", report.sscl().rate());
			row("Estimate", report.sscl().estimate());
		}
		return text.toString();
	}

	private void section(Object... headings) {
		text.append("\r\n");
		row(headings);
	}

	private void row(Object... cells) {
		for (int i = 0; i < cells.length; i++) {
			text.append(i == 0 ? "" : ",").append(cell(cells[i]));
		}
		text.append("\r\n");
	}

	private static String cell(Object value) {
		return switch (value) {
			case null -> NOT_AVAILABLE;
			case BigDecimal number -> number.toPlainString();
			case String words -> escape(words);
			default -> value.toString();
		};
	}

	/** A spreadsheet would run text that starts like a formula, so an apostrophe goes before it. */
	private static String escape(String words) {
		String safe = words.matches("(?s)[=+\\-@\\t\\r].*") ? "'" + words : words;
		return safe.matches("(?s).*[\",\\r\\n].*") ? '"' + safe.replace("\"", "\"\"") + '"' : safe;
	}

}
