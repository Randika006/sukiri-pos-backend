package com.sukiri.pos.dto.mapper;

import com.sukiri.pos.dto.response.IngredientResponse;
import com.sukiri.pos.dto.response.LowStockResponse;
import com.sukiri.pos.dto.response.StockMovementResponse;
import com.sukiri.pos.dto.response.StockMovementResponse.DeliveryDetails;
import com.sukiri.pos.entity.Delivery;
import com.sukiri.pos.entity.Ingredient;
import com.sukiri.pos.entity.StockMovement;

public final class StockMapper {

	private StockMapper() {
	}

	public static IngredientResponse toResponse(Ingredient ingredient) {
		return new IngredientResponse(ingredient.getId(), ingredient.getName(), ingredient.getUnit(),
				ingredient.getQuantity(), ingredient.getLowStockLevel(), ingredient.isLow(),
				ingredient.getAvgUnitCost(), ingredient.isActive(), ingredient.getVersion());
	}

	public static LowStockResponse toLowStock(Ingredient ingredient) {
		return new LowStockResponse(ingredient.getId(), ingredient.getName(), ingredient.getUnit(),
				ingredient.getQuantity(), ingredient.getLowStockLevel(),
				ingredient.getLowStockLevel().subtract(ingredient.getQuantity()));
	}

	public static StockMovementResponse toResponse(StockMovement movement) {
		Delivery delivery = movement.getDelivery();
		return new StockMovementResponse(movement.getId(), movement.getIngredient().getId(), movement.getType(),
				movement.getQuantityChange(), movement.getQuantityAfter(), movement.getUnitCost(), movement.getReason(),
				movement.getCreatedBy() == null ? null : movement.getCreatedBy().getFullName(), movement.getCreatedAt(), delivery == null ? null : new DeliveryDetails(delivery.getCostBeforeVat(),
						delivery.getVatPaid(), delivery.isVatReclaimable()));
	}

}
