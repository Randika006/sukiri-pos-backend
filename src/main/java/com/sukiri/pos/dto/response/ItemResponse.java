package com.sukiri.pos.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Cashiers see this, so it holds no cost or margin.
 *
 * @param hasRecipe an item without a recipe cannot be sold (REC-02)
 * @param inStock false when an ingredient is too low for even one serving. Sending the order to the kitchen would fail.
 * @param imageId the photo, at /api/item-images/{imageId}, or null for none
 */
public record ItemResponse(Long id, String name, Long categoryId, String categoryName, BigDecimal price,
		String description, boolean available, boolean active, boolean hasRecipe, boolean inStock, UUID imageId,
		long version) {
}
