package com.sukiri.pos.dto.response;

import java.math.BigDecimal;

/**
 * Cashiers see this, so it holds no cost or margin.
 *
 * @param hasRecipe an item without a recipe cannot be sold (REC-02)
 */
public record ItemResponse(Long id, String name, Long categoryId, String categoryName, BigDecimal price,
		String description, boolean available, boolean active, boolean hasRecipe, long version) {
}
