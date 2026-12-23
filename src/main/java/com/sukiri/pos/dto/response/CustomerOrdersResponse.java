package com.sukiri.pos.dto.response;

import java.math.BigDecimal;

/** @param totalSpent on paid orders, so without cancelled and voided ones (CUS-04) */
public record CustomerOrdersResponse(BigDecimal totalSpent, PageResponse<OrderSummaryResponse> orders) {
}
