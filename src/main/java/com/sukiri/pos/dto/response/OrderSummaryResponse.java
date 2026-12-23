package com.sukiri.pos.dto.response;

import com.sukiri.pos.entity.OrderStatus;
import com.sukiri.pos.entity.OrderType;
import java.math.BigDecimal;
import java.time.Instant;

/** @param overdue still open from an earlier day (ORD-08) */
public record OrderSummaryResponse(Long id, OrderType orderType, String tableRef, String customerName,
		OrderStatus status, BigDecimal total, String createdBy, Instant createdAt, boolean overdue) {
}
