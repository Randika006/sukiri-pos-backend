package com.sukiri.pos.dto.response;

import com.sukiri.pos.entity.ShiftStatus;
import java.math.BigDecimal;
import java.time.Instant;

/** @param difference null until the drawer was counted */
public record ShiftSummaryResponse(Long id, String userName, ShiftStatus status, boolean overdue, Instant openedAt,
		Instant closedAt, BigDecimal difference) {
}
