package com.sukiri.pos.dto.response;

import com.sukiri.pos.entity.Unit;
import java.math.BigDecimal;

/** Cashiers see this, so it holds no cost. */
public record LowStockResponse(Long ingredientId, String name, Unit unit, BigDecimal quantity, BigDecimal lowStockLevel,
		BigDecimal shortfall) {
}
