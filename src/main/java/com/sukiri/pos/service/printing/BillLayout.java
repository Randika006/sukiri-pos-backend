package com.sukiri.pos.service.printing;

import com.sukiri.pos.config.PrintingProperties;
import com.sukiri.pos.dto.response.SettingsResponse;
import com.sukiri.pos.entity.Bill;
import com.sukiri.pos.entity.Discount;
import com.sukiri.pos.entity.DiscountType;
import com.sukiri.pos.entity.Order;
import com.sukiri.pos.entity.OrderLine;
import com.sukiri.pos.entity.OrderType;
import com.sukiri.pos.entity.Payment;
import com.sukiri.pos.entity.PaymentMethod;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.service.calculation.OrderCalculator;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/** The customer's bill in spec section 10.2. It never shows food cost or profit (BILL-08). */
@Component
public class BillLayout {

	/** For the preview of a bill that was never printed. It gets its number when it is. */
	public static final long NO_NUMBER = 0;

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

	private final int width;

	private final Clock clock;

	BillLayout(PrintingProperties properties, Clock clock) {
		this.width = properties.width();
		this.clock = clock;
	}

	/**
	 * @param payment null while the order is not paid
	 * @param printedBy shown on a bill that is not paid yet
	 */
	public String render(Bill bill, Payment payment, BillHeading heading, SettingsResponse business, User printedBy,
			Instant now) {
		Order order = bill.getOrder();
		TicketText text = new TicketText(width).rule('=');
		header(text, order, business);
		if (heading == BillHeading.REVISED || heading == BillHeading.COPY || heading == BillHeading.VOID) {
			text.centred("*** " + heading + " ***");
		}
		text.rule('=')
			.sides("Bill: " + (bill.getBillNumber() == NO_NUMBER ? "(not printed yet)" : "%06d".formatted(bill.getBillNumber())),
					 "Order: %06d".formatted(order.getId()))
			.sides(order.getOrderType() == OrderType.DINE_IN ? "Dine-in" : "Takeaway",
					order.getTableRef() == null ? "" : "Table: " + order.getTableRef())
			.sides(TIME.format((payment == null ? now : payment.getPaidAt()).atZone(clock.getZone())),
					"By: " + (payment == null ? printedBy : payment.getReceivedBy()).getFullName())
			.wrapped("Customer: ", order.getCustomer() == null ? "Walk-in" : order.getCustomer().getName())
			.rule('-');
		order.chargedLines().forEach(line -> item(text, line));
		text.rule('-');
		totals(text, order);
		if (payment != null) {
			payment(text, payment);
		}
		text.rule('-').centred(payment == null ? "UNPAID" : heading == BillHeading.VOID ? "VOID" : "PAID");
		if (business.receiptFooter() != null) {
			business.receiptFooter().lines().forEach(text::centredWrapped);
		}
		return text.rule('=').toString();
	}

	private static void header(TicketText text, Order order, SettingsResponse business) {
		text.centredWrapped(business.businessName());
		if (business.address() != null) {
			business.address().lines().forEach(text::centredWrapped);
		}
		if (business.phone() != null) {
			text.centred(business.phone());
		}
		// A bill without VAT must not look like one from a VAT-registered business (BILL-12).
		if (order.getVatRate().signum() > 0 && business.tin() != null) {
			text.centred("VAT No: " + business.tin());
		}
	}

	private static void item(TicketText text, OrderLine line) {
		text.wrapped("", line.getItemName())
			.sides("  " + line.getQuantity() + " x " + MoneyText.format(line.getUnitPrice()),
					MoneyText.format(OrderCalculator.grossOf(line.getUnitPrice(), line.getQuantity())));
		if (line.getDiscount() != null) {
			text.sides("  Discount" + percent(line.getDiscount()),
					MoneyText.format(line.getDiscountAmount().negate()));
		}
	}

	/** Lines that are zero are left out (BILL-04). */
	private static void totals(TicketText text, Order order) {
		text.sides("Gross subtotal", MoneyText.format(order.getGrossSubtotal()));
		amount(text, "Item discounts", order.getLineDiscountTotal().negate());
		if (order.getDiscount() != null) {
			amount(text, "Discount" + percent(order.getDiscount()), order.getOrderDiscountAmount().negate());
		}
		text.sides("Net subtotal", MoneyText.format(order.getNetSubtotal()));
		amount(text, "Service charge " + rate(order.getServiceChargeRate()), order.getServiceCharge());
		amount(text, "VAT " + rate(order.getVatRate()), order.getVat());
		text.rule('-').sides("TOTAL", MoneyText.format(order.getTotal()));
		String included = included(order);
		if (!included.isEmpty()) {
			text.wrapped("", "Prices include " + included + ".");
		}
	}

	private static void payment(TicketText text, Payment payment) {
		if (payment.getMethod() == PaymentMethod.CASH) {
			text.sides("Cash", MoneyText.format(payment.getCashReceived()))
				.sides("Change", MoneyText.format(payment.getChangeGiven()));
		}
		else {
			text.sides("Card", MoneyText.format(payment.getAmount()));
			if (payment.getCardReference() != null) {
				text.sides("Reference", payment.getCardReference());
			}
		}
	}

	private static void amount(TicketText text, String label, BigDecimal amount) {
		if (amount.signum() != 0) {
			text.sides(label, MoneyText.format(amount));
		}
	}

	private static String percent(Discount discount) {
		return discount.getType() == DiscountType.PERCENT ? " (" + rate(discount.getValue()) + ")" : "";
	}

	/** 10.00 as "10%" */
	private static String rate(BigDecimal percent) {
		return percent.stripTrailingZeros().toPlainString() + "%";
	}

	/** BILL-11 */
	private static String included(Order order) {
		boolean serviceCharge = order.isPricesIncludeServiceCharge() && order.getServiceChargeRate().signum() > 0;
		boolean vat = order.isPricesIncludeVat() && order.getVatRate().signum() > 0;
		if (serviceCharge && vat) {
			return "service charge and VAT";
		}
		return serviceCharge ? "service charge" : vat ? "VAT" : "";
	}

}
