package com.sukiri.pos.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

/** The whole recipe. It replaces the previous one. */
public record RecipeRequest(@NotNull Long version, @NotEmpty @Size(max = 100) List<@NotNull @Valid Line> lines) {

	/** @param quantity in the ingredient's own unit, for one unit of the item */
	public record Line(@NotNull Long ingredientId,
			@NotNull @Positive @Digits(integer = 11, fraction = 3) BigDecimal quantity) {
	}

}
