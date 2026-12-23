package com.sukiri.pos.service.impl;

import com.sukiri.pos.entity.CashMovementType;
import com.sukiri.pos.entity.CashShift;
import com.sukiri.pos.entity.PaymentMethod;
import com.sukiri.pos.entity.ShiftStatus;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.repo.CashMovementRepository;
import com.sukiri.pos.repo.CashShiftRepository;
import com.sukiri.pos.repo.OrderVoidRepository;
import com.sukiri.pos.repo.PaymentRepository;
import com.sukiri.pos.security.CurrentUser;
import com.sukiri.pos.service.calculation.DrawerCash;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

/** The logged-in user's drawer, and what should be in it. */
@Component
class ShiftDrawer {

	private final CashShiftRepository shifts;

	private final CashMovementRepository movements;

	private final PaymentRepository payments;

	private final OrderVoidRepository voids;

	private final Clock clock;

	ShiftDrawer(CashShiftRepository shifts, CashMovementRepository movements, PaymentRepository payments,
			OrderVoidRepository voids, Clock clock) {
		this.shifts = shifts;
		this.movements = movements;
		this.payments = payments;
		this.voids = voids;
		this.clock = clock;
	}

	/** Payments of orders voided later stay in the sales, because their refund is counted too. */
	DrawerCash of(CashShift shift) {
		Long id = shift.getId();
		return new DrawerCash(shift.getOpeningFloat(), payments.total(id, PaymentMethod.CASH).setScale(2),
				movements.total(id, CashMovementType.IN).setScale(2),
				movements.total(id, CashMovementType.OUT).setScale(2),
				voids.totalRefunds(id, PaymentMethod.CASH).setScale(2),
				payments.total(id, PaymentMethod.CARD).setScale(2),
				voids.totalRefunds(id, PaymentMethod.CARD).setScale(2));
	}

	/**
	 * Locks the user's open shift (SHF-01, SHF-08). Lock the order first.
	 * @param action what needs the shift, such as "take a payment"
	 */
	CashShift lockOpenShift(String action) {
		CashShift shift = shifts.findCurrentOfForUpdate(CurrentUser.get().id())
			.filter(current -> current.getStatus() == ShiftStatus.OPEN)
			.orElseThrow(() -> new ApiException(ErrorCode.NO_OPEN_SHIFT, "Open a shift before you " + action + "."));
		if (shift.getBusinessDate().isBefore(LocalDate.now(clock))) {
			throw new ApiException(ErrorCode.NO_OPEN_SHIFT,
					"Your shift is from an earlier day. Close it and open a new one before you " + action + ".");
		}
		return shift;
	}

}
