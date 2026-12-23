package com.sukiri.pos.service.printing;

import com.sukiri.pos.entity.Bill;
import com.sukiri.pos.entity.OrderStatus;

/** What a print of a bill is marked as (BILL-05 to BILL-07) */
public enum BillHeading {

	UNPAID, REVISED, PAID, COPY, VOID;

	/** @param bill as it was before this print */
	public static BillHeading of(Bill bill) {
		OrderStatus status = bill.getOrder().getStatus();
		if (status == OrderStatus.VOIDED) {
			return VOID;
		}
		if (status == OrderStatus.PAID) {
			return bill.getPaidPrintedAt() == null ? PAID : COPY;
		}
		return bill.isOutdated() ? REVISED : UNPAID;
	}

}
