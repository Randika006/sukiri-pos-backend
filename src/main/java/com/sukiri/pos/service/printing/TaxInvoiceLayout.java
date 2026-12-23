package com.sukiri.pos.service.printing;

import com.sukiri.pos.config.PrintingProperties;
import com.sukiri.pos.entity.Order;
import com.sukiri.pos.entity.OrderLine;
import com.sukiri.pos.entity.PaymentMethod;
import com.sukiri.pos.entity.TaxInvoice;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/**
 * The format in Gazette 2481/22 (TAX-04). The seller comes first and the buyer below, which the gazette allows and which
 * fits a narrow receipt.
 */
@Component
public class TaxInvoiceLayout {

	public static final String TITLE = "TAX INVOICE";

	public static final String COPY = "COPY ONLY";

	public static final String CANCELLED = "CANCELLED";

	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MM/dd/yyyy");

	private final int width;

	TaxInvoiceLayout(PrintingProperties properties) {
		this.width = properties.width();
	}

	/** @param heading null for the original */
	public String render(TaxInvoice invoice, String heading) {
		TicketText text = new TicketText(width).rule('=').centred(TITLE);
		if (heading != null) {
			text.centred("*** " + heading + " ***");
		}
		text.rule('=')
			.wrapped("", "SUPPLIER")
			.wrapped("TIN:     ", invoice.getSellerTin())
			.wrapped("Name:    ", invoice.getSellerName())
			.wrapped("Address: ", oneLine(invoice.getSellerAddress()));
		if (invoice.getSellerPhone() != null) {
			text.wrapped("Tel:     ", invoice.getSellerPhone());
		}
		text.rule('-')
			.wrapped("", "PURCHASER")
			.wrapped("TIN:     ", invoice.getBuyerTin() == null ? "None (government body)" : invoice.getBuyerTin())
			.wrapped("Name:    ", invoice.getBuyerName())
			.wrapped("Address: ", oneLine(invoice.getBuyerAddress()))
			.rule('-')
			.sides("Tax Invoice No.", invoice.getInvoiceNumber())
			.sides("Date of Invoice", DATE.format(invoice.getInvoiceDate()))
			.sides("Date of Supply", DATE.format(invoice.getSupplyDate()))
			.sides("Order", "%06d".formatted(invoice.getOrder().getId()))
			.rule('-')
			.sides("Item, quantity x unit price", "Amount excl. VAT");
		supply(text, invoice.getOrder());
		return text.rule('-')
			.sides("Total value of supply", MoneyText.format(invoice.getValueOfSupply()))
			.sides("VAT " + invoice.getVatRate().stripTrailingZeros().toPlainString() + "%",
					MoneyText.format(invoice.getVat()))
			.sides("TOTAL INCLUDING VAT", MoneyText.format(invoice.getTotal()))
			.rule('-')
			.sides("Mode of payment", invoice.getPaymentMethod() == PaymentMethod.CASH ? "Cash" : "Credit/Debit card")
			.rule('=')
			.toString();
	}

	/** Amounts are after discounts. Together with the service charge they add up to the value of supply (TAX-05). */
	private static void supply(TicketText text, Order order) {
		for (OrderLine line : order.chargedLines()) {
			text.wrapped("", line.getItemName())
				.sides("  " + line.getQuantity() + " x " + MoneyText.format(unitPrice(line)),
						MoneyText.format(line.getNetAmount()));
		}
		if (order.getServiceCharge().signum() != 0) {
			text.sides("Service charge", MoneyText.format(order.getServiceCharge()));
		}
	}

	/** Without VAT and after discounts, like the amount beside it, which is exact when this had to be rounded */
	private static BigDecimal unitPrice(OrderLine line) {
		return line.getNetAmount().divide(BigDecimal.valueOf(line.getQuantity()), 2, RoundingMode.HALF_UP);
	}

	private static String oneLine(String address) {
		return String.join(", ", address.lines().map(String::strip).toList()).replace(",,", ",");
	}

}
