package com.sukiri.pos.service.printing;

import com.sukiri.pos.config.PrintingProperties;
import com.sukiri.pos.entity.CashMovement;
import com.sukiri.pos.entity.CashMovementType;
import com.sukiri.pos.entity.CashShift;
import com.sukiri.pos.service.calculation.DrawerCash;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Component;

/** Printed when a shift is closed (REP-15). */
@Component
public class ShiftReportLayout {

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

	private final int width;

	private final Clock clock;

	ShiftReportLayout(PrintingProperties properties, Clock clock) {
		this.width = properties.width();
		this.clock = clock;
	}

	/** @param shift must be closed */
	public String render(CashShift shift, DrawerCash cash, List<CashMovement> movements, boolean reprint) {
		TicketText report = new TicketText(width).rule('=').centred("SHIFT REPORT");
		if (reprint) {
			report.centred("*** " + PrintQueue.REPRINT + " ***");
		}
		report.rule('=')
			.sides("Shift: %04d".formatted(shift.getId()), "Cashier: " + shift.getUser().getFullName())
			.sides("Opened", time(shift.getOpenedAt()))
			.sides("Closed", time(shift.getClosedAt()));
		if (!shift.getClosedBy().getId().equals(shift.getUser().getId())) {
			report.sides("Closed by", shift.getClosedBy().getFullName());
		}
		report.rule('-')
			.sides("Opening float", MoneyText.format(cash.openingFloat()))
			.sides("Cash sales", MoneyText.format(cash.cashSales()))
			.sides("Cash in", MoneyText.format(cash.cashIn()))
			.sides("Cash out", MoneyText.format(cash.cashOut().negate()))
			.sides("Cash refunds", MoneyText.format(cash.cashRefunds().negate()))
			.rule('-')
			.sides("Expected cash", MoneyText.format(shift.getExpectedCash()))
			.sides("Counted cash", MoneyText.format(shift.getCountedCash()))
			.sides("Difference", difference(shift.getDifference()));
		if (shift.getDifferenceReason() != null) {
			report.wrapped("  Reason: ", shift.getDifferenceReason());
		}
		report.rule('-')
			.sides("Card sales (not in drawer)", MoneyText.format(cash.cardSales()))
			.sides("Card refunds (not in drawer)", MoneyText.format(cash.cardRefunds().negate()));
		if (!movements.isEmpty()) {
			report.rule('-').wrapped("", "Cash in and out");
			for (CashMovement movement : movements) {
				boolean in = movement.getType() == CashMovementType.IN;
				report
					.sides((in ? "In  " : "Out ") + time(movement.getCreatedAt()),
							MoneyText.format(in ? movement.getAmount() : movement.getAmount().negate()))
					.wrapped("    ", movement.getReason());
			}
		}
		return report.rule('=').toString();
	}

	private static String difference(BigDecimal difference) {
		return switch (difference.signum()) {
			case 0 -> "Exact";
			case 1 -> MoneyText.format(difference) + " over";
			default -> MoneyText.format(difference.negate()) + " short";
		};
	}

	private String time(Instant instant) {
		return TIME.format(instant.atZone(clock.getZone()));
	}

}
