package com.sukiri.pos.dto.response;

import com.sukiri.pos.entity.PaymentMethod;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * @param outdated true when the order changed since the bill was last printed (BILL-06)
 * @param payment null until the order is paid
 * @param refund null unless the order was voided
 */
public record BillResponse(long number, boolean outdated, PrintJobResponse lastPrint, Payment payment,
		Refund refund) {

	/** The cash amounts are null for a card. */
	public record Payment(PaymentMethod method, BigDecimal amount, BigDecimal cashReceived, BigDecimal changeGiven,
			String cardReference, String receivedBy, Instant paidAt) {
	}

	/** What staff give back by hand (VOID-10) */
	public record Refund(PaymentMethod method, BigDecimal amount, String reason, String voidedBy, String approvedBy,
			Instant voidedAt) {
	}

}
