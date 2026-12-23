package com.sukiri.pos.service.printing;

import com.sukiri.pos.config.PrintingProperties;
import com.sukiri.pos.entity.Kot;
import com.sukiri.pos.entity.KotLine;
import com.sukiri.pos.entity.KotType;
import com.sukiri.pos.entity.Order;
import com.sukiri.pos.entity.OrderType;
import java.time.Clock;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/** The kitchen ticket in spec section 10.1. It never shows prices (KOT-02). */
@Component
public class KotLayout {

	public static final String REPRINT = "REPRINT";

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

	private final int width;

	private final Clock clock;

	KotLayout(PrintingProperties properties, Clock clock) {
		this.width = properties.width();
		this.clock = clock;
	}

	public String render(Kot kot, boolean reprint) {
		Order order = kot.getOrder();
		TicketText ticket = new TicketText(width).rule('=').centred("KITCHEN ORDER TICKET");
		if (kot.getType() != KotType.NEW) {
			ticket.centred("*** " + kot.getType() + " ***");
		}
		if (reprint) {
			ticket.centred("*** " + REPRINT + " ***");
		}
		ticket.rule('=')
			.sides("KOT: %04d".formatted(kot.getId()), "Order: %06d".formatted(order.getId()))
			.sides(order.getOrderType() == OrderType.DINE_IN ? "Dine-in" : "Takeaway",
					order.getTableRef() == null ? "" : "Table: " + order.getTableRef())
			.sides(TIME.format(kot.getCreatedAt().atZone(clock.getZone())), "By: " + kot.getCreatedBy().getFullName())
			.rule('-');
		if (kot.getType() == KotType.CANCELLED) {
			ticket.wrapped("", "Stop preparing:");
		}
		for (KotLine line : kot.getLines()) {
			ticket.wrapped(line.getQuantity() + " x ", line.getItemName());
			if (line.getNotes() != null) {
				ticket.wrapped("    * ", line.getNotes());
			}
		}
		return ticket.rule('=').toString();
	}

}
