package com.sukiri.pos.dto.mapper;

import com.sukiri.pos.dto.response.CategoryResponse;
import com.sukiri.pos.dto.response.ItemResponse;
import com.sukiri.pos.dto.response.RecipeResponse;
import com.sukiri.pos.entity.Category;
import com.sukiri.pos.entity.Item;
import com.sukiri.pos.entity.RecipeLine;

public final class MenuMapper {

	private MenuMapper() {
	}

	public static CategoryResponse toResponse(Category category) {
		return new CategoryResponse(category.getId(), category.getName(), category.getSortOrder(), category.isActive(),
				category.getVersion());
	}

	public static ItemResponse toResponse(Item item, boolean hasRecipe, boolean inStock) {
		return new ItemResponse(item.getId(), item.getName(), item.getCategory().getId(), item.getCategory().getName(),
				item.getPrice(), item.getDescription(), item.isAvailable(), item.isActive(), hasRecipe, inStock,
				item.getImageId(), item.getVersion());
	}

	public static RecipeResponse.Line toResponse(RecipeLine line) {
		return new RecipeResponse.Line(line.getIngredient().getId(), line.getIngredient().getName(),
				line.getIngredient().getUnit(), line.getQuantity(), line.getIngredient().getAvgUnitCost());
	}

}
