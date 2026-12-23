package com.sukiri.pos.dto.response;

import com.sukiri.pos.entity.Unit;
import java.math.BigDecimal;
import java.util.List;

/** For admins only. The estimates are null when there is no recipe. */
public record RecipeResponse(Long itemId, String itemName, long version, BigDecimal price, List<Line> lines,
		BigDecimal estimatedFoodCost, BigDecimal estimatedProfit, BigDecimal estimatedMarginPercent) {

	public record Line(Long ingredientId, String ingredientName, Unit unit, BigDecimal quantity,
			BigDecimal averageUnitCost) {
	}

}
