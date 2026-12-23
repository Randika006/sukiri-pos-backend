package com.sukiri.pos.dto.mapper;

import com.sukiri.pos.dto.response.ShiftResponse;
import com.sukiri.pos.dto.response.ShiftSummaryResponse;
import com.sukiri.pos.entity.CashMovement;
import com.sukiri.pos.entity.CashShift;
import com.sukiri.pos.entity.PrintJob;
import com.sukiri.pos.entity.ShiftStatus;
import com.sukiri.pos.service.calculation.DrawerCash;
import java.time.LocalDate;
import java.util.List;

public final class ShiftMapper {

	private ShiftMapper() {
	}

	/** Leaves out every figure that would give away the expected cash before the count (SHF-05). */
	public static ShiftResponse toResponse(CashShift shift, List<CashMovement> movements, DrawerCash cash,
			PrintJob lastPrint, LocalDate today) {
		ShiftResponse.Result result = shift.getStatus() == ShiftStatus.OPEN ? null
				: new ShiftResponse.Result(cash.cashSales(), cash.cashIn(), cash.cashOut(), cash.cashRefunds(),
						shift.getExpectedCash(), shift.getCountedCash(), shift.getDifference(),
						shift.getDifferenceReason(), cash.cardSales(), cash.cardRefunds());
		return new ShiftResponse(shift.getId(), shift.getUser().getFullName(), shift.getStatus(),
				isOverdue(shift, today), shift.getOpeningFloat(), shift.getOpenedAt(),
				movements.stream().map(ShiftMapper::toResponse).toList(), result,
				shift.getClosedBy() == null ? null : shift.getClosedBy().getFullName(), shift.getClosedAt(),
				lastPrint == null ? null : KotMapper.toResponse(lastPrint));
	}

	public static ShiftSummaryResponse toSummary(CashShift shift, LocalDate today) {
		return new ShiftSummaryResponse(shift.getId(), shift.getUser().getFullName(), shift.getStatus(),
				isOverdue(shift, today), shift.getOpenedAt(), shift.getClosedAt(), shift.getDifference());
	}

	private static ShiftResponse.Movement toResponse(CashMovement movement) {
		return new ShiftResponse.Movement(movement.getId(), movement.getType(), movement.getAmount(),
				movement.getReason(), movement.getCreatedBy().getFullName(), movement.getCreatedAt());
	}

	private static boolean isOverdue(CashShift shift, LocalDate today) {
		return shift.getStatus() != ShiftStatus.CLOSED && shift.getBusinessDate().isBefore(today);
	}

}
