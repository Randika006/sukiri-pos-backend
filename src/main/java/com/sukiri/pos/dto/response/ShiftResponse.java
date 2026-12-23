package com.sukiri.pos.dto.response;

import com.sukiri.pos.entity.CashMovementType;
import com.sukiri.pos.entity.ShiftStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * @param overdue still open from an earlier day (SHF-08)
 * @param result null until the drawer was counted, so that nobody sees the expected amount first (SHF-05)
 * @param lastPrint the latest print of the report, or null until the shift is closed
 */
public record ShiftResponse(Long id, String userName, ShiftStatus status, boolean overdue, BigDecimal openingFloat,
		Instant openedAt, List<Movement> movements, Result result, String closedBy, Instant closedAt,
		PrintJobResponse lastPrint) {

	public record Movement(Long id, CashMovementType type, BigDecimal amount, String reason, String createdBy,
			Instant createdAt) {
	}

	/** @param difference above zero when there is too much cash, below when some is missing */
	public record Result(BigDecimal cashSales, BigDecimal cashIn, BigDecimal cashOut, BigDecimal cashRefunds,
			BigDecimal expectedCash, BigDecimal countedCash, BigDecimal difference, String differenceReason,
			BigDecimal cardSales, BigDecimal cardRefunds) {
	}

}
