package com.sukiri.pos.dto.response;

import com.sukiri.pos.entity.Unit;
import java.math.BigDecimal;

/** For admins only, because it shows cost. */
public record IngredientResponse(Long id, String name, Unit unit, BigDecimal quantity, BigDecimal lowStockLevel,
		boolean low, BigDecimal averageUnitCost, boolean active, long version) {
}
