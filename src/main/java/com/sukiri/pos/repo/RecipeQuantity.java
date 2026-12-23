package com.sukiri.pos.repo;

import java.math.BigDecimal;

/** @param quantity used to make one of the item */
public record RecipeQuantity(Long itemId, Long ingredientId, BigDecimal quantity) {
}
